'use strict';
// Shipment Platform UI — no build tooling, no framework. Browser -> actual REST APIs.
const API = Object.freeze({
    shipment: '',
    invoice: 'http://localhost:8082',
    pdf: 'http://localhost:8081',
    reports: 'http://localhost:8083',
    notifications: 'http://localhost:8084'
});
const STATUSES = ['CREATED', 'PICKED_UP', 'IN_TRANSIT', 'ARRIVED_AT_FACILITY', 'IN_DELIVERY', 'DELIVERED'];
const state = {
    view: 'shipments',
    page: 0,
    size: 10,
    totalPages: 0,
    selectedShipment: null,
    currentInvoice: null,
    jobs: new Map(),
    poller: null
};
const $ = id => document.getElementById(id);
const esc = value => String(value ?? '—').replace(/[&<>"']/g, ch => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;'
}[ch]));
const uuid = v => /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(String(v || '').trim());
const status = v => `<span class="status status-${esc(v)}">${esc(String(v || 'UNKNOWN').replaceAll('_', ' '))}</span>`;
const short = v => v ? String(v).slice(0, 8) + '…' + String(v).slice(-4) : '—';
const date = v => v ? esc(String(v).replace('T', ' ').slice(0, 19)) : '—';
const field = (label, value) => `<div class="detail-field"><small>${esc(label)}</small><strong>${esc(value)}</strong></div>`;
const formValue = (f, name) => String(new FormData(f).get(name) || '').trim();

function alertMessage(message, kind = 'success') {
    $('alerts').innerHTML = `<div class="alert alert-${kind} alert-dismissible fade show toast-alert" role="alert">${esc(message)}<button type="button" class="btn-close" data-bs-dismiss="alert"></button></div>`;
}

async function request(service, path, {method = 'GET', body, signal} = {}) {
    const headers = {Accept: 'application/json'};
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    let response;
    try {
        response = await fetch(API[service] + path, {
            method,
            headers,
            body: body === undefined ? undefined : JSON.stringify(body),
            signal
        });
    } catch (error) {
        throw new Error(`${service} connection failed (${API[service] || location.origin}). ${error.message}. Check service and CORS.`)
    }
    const text = await response.text();
    let data = null;
    if (text) {
        try {
            data = JSON.parse(text)
        } catch {
            data = text
        }
    }
    if (!response.ok) {
        let detail = typeof data === 'string' ? data : (data?.detail || data?.message || data?.error || 'Request failed');
        throw new Error(`${response.status} ${response.statusText}: ${detail}`)
    }
    return data;
}

function execute(fn) {
    return async (...args) => {
        try {
            await fn(...args)
        } catch (e) {
            console.error(e);
            alertMessage(e.message, 'danger')
        }
    }
}

function bindForm(id, fn) {
    $(id).addEventListener('submit', e => {
        e.preventDefault();
        execute(fn)(e)
    })
}

function selectView(view) {
    state.view = view;
    document.querySelectorAll('.view').forEach(v => v.classList.toggle('d-none', v.id !== 'view-' + view));
    document.querySelectorAll('[data-view]').forEach(b => b.classList.toggle('active', b.dataset.view === view));
    $('page-title').textContent = ({
        shipments: 'Shipments',
        invoices: 'Invoices',
        pdf: 'PDF generation',
        reports: 'Reports',
        notifications: 'Notifications',
        tools: 'Developer tools'
    })[view];
    execute(refresh)()
}

async function refresh() {
    if (state.view === 'shipments') await Promise.all([loadShipments(), loadStats()]);
    if (state.view === 'reports') await loadReports();
    if (state.view === 'notifications') await loadNotifications();
    if (state.view === 'pdf' && $('pdf-shipment-id').value.trim()) await loadPdfHistory()
}

async function loadShipments() {
    const data = await request('shipment', `/api/shipments?page=${state.page}&size=${state.size}`);
    state.totalPages = data.totalPages || 0;
    const rows = data.content || [];
    $('shipment-rows').innerHTML = rows.length ? rows.map(s => `<tr><td><div class="item-title">${esc(s.shipmentName)}</div></td><td>${esc(s.customerName || 'Unassigned')}</td><td>${status(s.shipmentStatus)}</td><td><span class="cell-id" title="${esc(s.shipmentId)}">${esc(short(s.shipmentId))}</span></td><td><button class="btn btn-outline-primary btn-sm" data-action="open-shipment" data-id="${esc(s.shipmentId)}">Open</button><button class="btn btn-outline-secondary btn-sm"
            data-action="send-notification"
            data-id="${esc(s.shipmentId)}">
        Notify
    </button></td></tr>`).join('') : '<tr><td colspan="5" class="muted-cell">No shipments found.</td></tr>';
    $('pagination-info').textContent = `Page ${state.page + 1} of ${Math.max(state.totalPages, 1)} · ${data.totalElements ?? 0} shipments`;
    $('prev-page').disabled = state.page === 0;
    $('next-page').disabled = state.page + 1 >= state.totalPages;
}

async function loadStats() {
    const list = await request('shipment', '/api/shipments/status-counts');
    let counts = Object.fromEntries(list.map(x => [x.status, x.count]));
    $('metric-total').textContent = list.reduce((n, x) => n + x.count, 0);
    $('metric-transit').textContent = counts.IN_TRANSIT || 0;
    $('metric-delivered').textContent = counts.DELIVERED || 0;
    $('metric-created').textContent = counts.CREATED || 0;
}

async function openShipment(id) {
    if (!uuid(id)) throw Error('Enter a valid shipment UUID');
    $('shipment-id').value = id;
    state.selectedShipment = id;
    const s = await request('shipment', `/api/shipments/${encodeURIComponent(id)}`);
    const summary = `<div class="detail-grid">${field('Name', s.shipmentName)}${field('Status', s.shipmentStatus)}${field('Description', s.shipmentDescription)}${field('Shipment ID', s.shipmentId)}</div>`;
    const options = STATUSES.map(x => `<option value="${x}" ${x === s.shipmentStatus ? 'selected' : ''}>${x.replaceAll('_', ' ')}</option>`).join('');
    $('shipment-detail').innerHTML = `${summary}
 <div class="row g-3"><div class="col-lg-6"><div class="operation-card"><h3>Update status</h3><form id="update-status-form"><select class="form-select mb-2" name="shipmentStatus">${options}</select><button class="btn btn-primary btn-sm">Save status</button></form></div></div>
 <div class="col-lg-6"><div class="operation-card"><h3>Assign / change customer</h3><form id="update-customer-form"><input class="form-control mono mb-2" name="customerId" placeholder="Customer UUID" required><button class="btn btn-outline-primary btn-sm">Update customer</button></form></div></div>
 <div class="col-lg-6"><div class="operation-card"><h3>Update current location</h3><form id="update-location-form"><input class="form-control mono mb-2" name="locationId" placeholder="Location UUID" required><button class="btn btn-outline-primary btn-sm">Update location</button></form></div></div>
 <div class="col-lg-6"><div class="operation-card"><h3>Invoice</h3><p>Creates or retries the selected invoice revision via shipment-service → invoice-service. Customer must be assigned. Complete each revision before creating the next one.</p><label for="invoice-revision" class="form-label">Revision number</label><input id="invoice-revision" type="number" min="1" max="2147483647" step="1" value="1" class="form-control mb-2"><button class="btn btn-outline-primary btn-sm" id="create-invoice-btn">Create / retry invoice</button><div id="created-invoice" class="small-note mt-2"></div></div></div>
 <div class="col-lg-6"><div class="operation-card"><h3>Add comment</h3><form id="add-comment-form"><textarea name="commentText" rows="2" maxlength="255" class="form-control mb-2" placeholder="Comment text" required></textarea><input name="addedBy" class="form-control mb-2" placeholder="Added by (optional)"><label class="form-check mb-2"><input name="priorityAction" class="form-check-input" type="checkbox"><span class="form-check-label">Priority action</span></label><button class="btn btn-outline-primary btn-sm">Add comment</button></form></div></div>
 <div class="col-lg-6"><div class="operation-card"><h3>PDF data & comments</h3><p>The PDF-data endpoint also provides shipment comments. It currently requires non-null customer and location associations in the backend.</p><button class="btn btn-outline-secondary btn-sm" id="load-pdf-data-btn">Load PDF data</button><div id="pdf-data-result" class="mt-3"></div></div></div>
 </div>`;
    bindForm('update-status-form', async e => {
        await request('shipment', `/api/shipments/${id}/status`, {
            method: 'PATCH',
            body: {shipmentStatus: formValue(e.target, 'shipmentStatus')}
        });
        alertMessage('Status updated');
        await openShipment(id);
        await Promise.all([loadShipments(), loadStats()])
    });
    for (const [formId, path, key] of [['update-customer-form', 'customer', 'customerId'], ['update-location-form', 'current-location', 'locationId']]) bindForm(formId, async e => {
        const value = formValue(e.target, key);
        if (!uuid(value)) throw Error('Enter a valid UUID');
        await request('shipment', `/api/shipments/${id}/${path}`, {method: 'PATCH', body: {[key]: value}});
        alertMessage(`${path} updated`)
    });
    bindForm('add-comment-form', async e => {
        const f = e.target;
        const body = {
            commentText: formValue(f, 'commentText'),
            addedBy: formValue(f, 'addedBy') || null,
            priorityAction: new FormData(f).has('priorityAction')
        };
        await request('shipment', `/api/shipments/${id}/comments`, {method: 'POST', body});
        alertMessage('Comment added');
        f.reset()
    });
    $('create-invoice-btn').onclick = () => execute(async () => {
        const revision = Number($('invoice-revision').value);
        if (!Number.isInteger(revision) || revision < 1 || revision > 2147483647) throw Error('Enter a positive revision number');
        const result = await request('shipment', `/api/shipments/${id}/invoice/revisions/${revision}`, {method: 'POST'});
        $('created-invoice').innerHTML = `Invoice UUID: <code>${esc(result?.invoiceId)}</code>`;
        if (result?.invoiceId) {
            $('invoice-id').value = result.invoiceId
        }
        alertMessage('Invoice creation request completed')
    })();
    $('load-pdf-data-btn').onclick = () => execute(async () => {
        const data = await request('shipment', `/api/shipments/${id}/pdf-data`);
        const comments = data.shipmentComments || [];
        $('pdf-data-result').innerHTML = `<div class="small-note mb-2">${esc(data.customerName)} · ${esc(data.currentLocation)} → ${esc(data.destinationLocation)}</div><div class="small-note mb-2">${comments.length} comment(s)</div>${comments.map(c => `<div class="border rounded p-2 mb-2"><span class="small">${esc(c.commentText)} ${c.priorityAction ? '⚑' : ''}</span><div class="d-flex justify-content-between align-items-center mt-1"><small class="text-muted">${esc(c.addedBy || 'Unknown')} · ${date(c.commentDate)}</small><button class="btn btn-outline-danger btn-sm" data-action="delete-comment" data-shipment-id="${esc(id)}" data-id="${esc(c.commentId)}">Delete</button></div></div>`).join('')}`;
    })();
}

async function createShipment(e) {
    const f = e.target;
    const body = {
        shipmentName: formValue(f, 'shipmentName'),
        shippingType: formValue(f, 'shippingType'),
        shipmentDescription: formValue(f, 'shipmentDescription') || null
    };
    for (const k of ['customerId', 'currentLocationId', 'destinationLocationId', 'assignedCourierId']) {
        const v = formValue(f, k);
        if (v && !uuid(v)) throw Error(`Invalid ${k} UUID`);
        body[k] = v || null
    }
    for (const k of ['weightKg', 'declaredValue']) {
        const v = formValue(f, k);
        body[k] = v === '' ? null : Number(v)
    }
    const result = await request('shipment', '/api/shipments', {method: 'POST', body});
    bootstrap.Modal.getInstance($('createModal'))?.hide();
    f.reset();
    alertMessage(`Created shipment ${result.shipmentName} (${result.shipmentId})`);
    state.page = 0;
    await Promise.all([loadShipments(), loadStats()]);
    await openShipment(result.shipmentId)
}

async function searchInvoices(e) {
    const f = e.target;
    const keys = ['invoiceNumber', 'shipmentName', 'customerName', 'invoiceStatus', 'invoiceType'];
    const body = {};
    for (const k of keys) {
        const v = formValue(f, k);
        if (v) body[k] = v
    }
    const list = await request('invoice', '/api/invoices/search', {method: 'POST', body});
    $('invoice-rows').innerHTML = list.length ? list.map(i => `<tr><td>${esc(i.invoiceNumber)}</td><td>${esc(i.shipmentName)}</td><td>${esc(i.customerName)}</td><td>${status(i.invoiceStatus)}</td><td>${esc(i.invoiceType)}</td></tr>`).join('') : '<tr><td colspan="5" class="muted-cell">No invoices matched.</td></tr>';
    alertMessage(`${list.length} invoices found`)
}

async function loadInvoice() {
    const id = $('invoice-id').value.trim();
    if (!uuid(id)) throw Error('Enter a valid invoice UUID');
    const d = await request('invoice', `/api/invoices/${id}`);
    state.currentInvoice = id;
    $('invoice-detail').innerHTML = `<div class="detail-grid">${field('Invoice number', d.invoiceNumber)}${field('Shipment', d.shipmentName)}${field('Customer', d.customerName)}${field('Status', d.invoiceStatus)}${field('Type', d.invoiceType)}${field('Rate / km', d.ratePerKm)}${field('Kilometers', d.kilometersSpent)}${field('Taxes', d.taxes)}${field('Additional charges', d.additionalCharges)}${field('Total amount', d.totalAmount)}${field('Issued at', d.issuedAt)}${field('Issued by', d.issuedBy)}${field('Billing address', d.billingAddress)}</div><div class="operation-card"><h3>Update invoice amounts</h3><p>Each PATCH sends a raw JSON number, matching the current BigDecimal controller signature.</p><form id="invoice-update-form" class="row g-2"><div class="col-md-5"><select name="attribute" class="form-select"><option value="rate-per-km">Rate per km</option><option value="taxes">Taxes</option><option value="additional-charges">Additional charges</option></select></div><div class="col-md-4"><input name="amount" type="number" step="0.01" min="0" class="form-control" placeholder="Amount" required></div><div class="col-md-3"><button class="btn btn-primary w-100">Update</button></div></form></div>`;
    bindForm('invoice-update-form', async e => {
        const f = e.target;
        const amount = formValue(f, 'amount');
        if (!/^(?:\d+)(?:\.\d+)?$/.test(amount)) throw Error('Enter a nonnegative amount');
        const attribute = formValue(f, 'attribute');
        await request('invoice', `/api/invoices/${id}/${attribute}`, {method: 'PATCH', body: Number(amount)});
        alertMessage('Invoice updated');
        await loadInvoice()
    })
}

function renderJobs() {
    const list = [...state.jobs.values()].sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || '')));
    $('pdf-jobs').innerHTML = list.length ? list.map(j => `<div class="job-row"><div class="d-flex align-items-center justify-content-between flex-wrap gap-2"><div><strong class="mono">${esc(j.jobId)}</strong><div class="small-note">Shipment: ${esc(short(j.shipmentId))} · Created: ${date(j.createdAt)}</div></div><div class="d-flex align-items-center gap-2">${status(j.status)}<button class="btn btn-outline-secondary btn-sm" data-action="refresh-job" data-id="${esc(j.jobId)}">Refresh</button>${j.status === 'COMPLETED' ? `<button class="btn btn-primary btn-sm" data-action="download-job" data-id="${esc(j.jobId)}">Download</button>` : ''}</div></div>${j.errorMessage ? `<div class="text-danger small mt-2">${esc(j.errorMessage)}</div>` : ''}</div>`).join('') : '<div class="empty-state">No jobs loaded.</div>'
}

async function loadJob(jobId) {
    if (!uuid(jobId)) throw Error('Invalid PDF job UUID');
    const job = await request('pdf', `/api/pdf-jobs/${jobId}`);
    if (!job || !job.jobId) throw Error('Job not found');
    state.jobs.set(job.jobId, job);
    renderJobs();
    return job
}

async function loadPdfHistory() {
    const id = $('pdf-shipment-id').value.trim();
    if (!uuid(id)) throw Error('Enter a valid shipment UUID');
    const jobs = await request('pdf', `/api/shipments/${id}/pdf-jobs`);
    for (const job of jobs) state.jobs.set(job.jobId, job);
    renderJobs()
}

async function startPdf() {
    const id = $('pdf-shipment-id').value.trim();
    if (!uuid(id)) throw Error('Enter a valid shipment UUID');
    const jobId = await request('pdf', `/api/shipments/${id}/pdf-jobs`, {method: 'POST'});
    $('pdf-job-id').value = jobId;
    alertMessage(`PDF job started: ${jobId}`);
    await loadJob(jobId);
    startPolling()
}

function startPolling() {
    if (state.poller) return;
    state.poller = setInterval(async () => {
        const pending = [...state.jobs.values()].filter(j => ['PENDING', 'RUNNING'].includes(j.status));
        if (!pending.length) {
            clearInterval(state.poller);
            state.poller = null;
            return
        }
        await Promise.all(pending.map(j => loadJob(j.jobId).catch(console.error)))
    }, 2500)
}

async function downloadJob(id) {
    const response = await fetch(`${API.pdf}/api/pdf-jobs/${encodeURIComponent(id)}/file`);
    if (!response.ok) throw Error(`PDF download failed: ${response.status} ${await response.text()}`);
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `shipment-${id}.pdf`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 60000)
}

async function loadReports() {
    const [counts, shipments] = await Promise.all([request('reports', '/api/reports/shipments/status-counts'), request('reports', '/api/reports/shipments')]);
    const max = Math.max(1, ...counts.map(c => Number(c.count)));
    $('report-counts').innerHTML = counts.length ? counts.map(c => `<div class="report-count"><div>${status(c.status || c.shipmentStatus)}</div><div class="data-bar"><div class="data-fill" style="width:${Math.max(0, Math.min(100, Number(c.count) / max * 100))}%"></div></div><strong>${esc(c.count)}</strong></div>`).join('') : '<div class="small-note">No report projection data yet.</div>';
    $('report-rows').innerHTML = shipments.length ? shipments.map(s => `<tr><td><strong>${esc(s.shipmentName)}</strong><div class="cell-id">${esc(short(s.shipmentId))}</div></td><td>${status(s.shipmentStatus)}</td><td>${date(s.createdAt)}</td><td>${date(s.statusChangedAt)}</td></tr>`).join('') : '<tr><td colspan="4" class="muted-cell">No reports yet.</td></tr>'
}

async function loadNotifications() {
    const list = await request('notifications', '/api/notifications');
    $('notification-rows').innerHTML = list.length ? list.map(n => `<tr><td>${date(n.createdAt)}</td><td>${esc(n.eventType)}</td><td class="cell-id" title="${esc(n.referenceId)}">${esc(short(n.referenceId))}</td><td>${esc(n.message)}</td></tr>`).join('') : '<tr><td colspan="4" class="muted-cell">No notifications yet.</td></tr>'
}

async function sendKafka() {
    const message = $('kafka-message').value.trim();
    if (!message) throw Error('Enter a message');
    await request('shipment', `/api/internal/kafka/messages?message=${encodeURIComponent(message)}`, {method: 'POST'});
    alertMessage('Test message submitted to Kafka producer')
}

function register() {
    document.querySelectorAll('[data-view]').forEach(b => b.onclick = () => selectView(b.dataset.view));
    $('refresh-btn').onclick = () => execute(refresh)();
    $('prev-page').onclick = () => execute(async () => {
        state.page--;
        await loadShipments()
    })();
    $('next-page').onclick = () => execute(async () => {
        state.page++;
        await loadShipments()
    })();
    $('page-size').onchange = () => execute(async () => {
        state.page = 0;
        state.size = Number($('page-size').value);
        await loadShipments()
    })();
    bindForm('shipment-lookup', () => openShipment($('shipment-id').value.trim()));
    bindForm('create-shipment-form', createShipment);
    bindForm('invoice-search', searchInvoices);
    bindForm('invoice-lookup', loadInvoice);
    bindForm('pdf-shipment-form', startPdf);
    $('pdf-history-btn').onclick = () => execute(loadPdfHistory)();
    bindForm('pdf-job-lookup', () => loadJob($('pdf-job-id').value.trim()));
    bindForm('kafka-form', sendKafka);
    document.addEventListener('click', e => {
        const b = e.target.closest('[data-action]');
        if (!b) return;
        const id = b.dataset.id;
        switch (b.dataset.action) {
            case'open-shipment':
                execute(() => openShipment(id))();
                break;
            case 'send-notification':
                execute(async () => {
                    await request(
                        'shipment',
                        `/api/shipments/${id}/notifications`,
                        { method: 'POST' }
                    );
                    alertMessage('Notification request completed');
                })();
                break;
            case'delete-comment':
                execute(async () => {
                    if (!confirm('Delete this comment?')) return;
                    await request('shipment', `/api/shipments/${b.dataset.shipmentId}/comments/${id}`, {method: 'DELETE'});
                    alertMessage('Comment deleted');
                    $('load-pdf-data-btn')?.click()
                })();
                break;
            case'refresh-job':
                execute(() => loadJob(id))();
                break;
            case'download-job':
                execute(() => downloadJob(id))();
                break;
        }
    });
    $('endpoints').innerHTML = Object.entries(API).map(([key, url]) => `<div class="d-flex justify-content-between border-bottom py-2"><strong>${esc(key)}</strong><code>${esc(url || location.origin)}</code></div>`).join('') + '<p class="small-note mt-3">All requests use real endpoints. Cross-origin services need local CORS configuration.</p>';
    execute(refresh)();
}

register();
