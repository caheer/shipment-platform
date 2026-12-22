# Shipment-service REST API design review

I reviewed all **5 REST controllers and 14 endpoints** in `shipment-service`, together with their service implementations, repositories, DTOs, exception handling, frontend consumers, microservice integrations and existing tests.

**No files have been modified.**

The API already has several good foundations, particularly the use of DTOs, UUID identifiers, transactional service methods and dedicated update operations. The main opportunities for improvement are endpoint consistency, resource modelling, search functionality, validation, error responses and retry behaviour.

## 1. Executive summary

| Area | Current assessment | Priority |
|---|---|---|
| Resource-based endpoint naming | Several action-based URLs | High |
| URL consistency | Mixed singular, plural and camelCase paths | High |
| HTTP methods | Mostly appropriate | Medium |
| HTTP status codes | Some incorrect or incomplete responses | High |
| Path variables and query parameters | Generally appropriate, search incomplete | Medium |
| Resource relationships | Comments and statistics need improvement | High |
| Pagination, filtering and sorting | Partially implemented | High |
| Request and response DTOs | Good foundation, one entity exposed directly | High |
| Validation | Inconsistent coverage | High |
| Error handling | Inconsistent response formats and unhandled exceptions | High |
| Idempotency | Good invoice foundation, other operations need attention | High |
| API integration tests | Very limited controller coverage | High |

My recommendation is to standardize the service around the following resource hierarchy.

```text
/api/shipments
    /{shipmentId}
        /status
        /customer
        /current-location
        /comments
            /{commentId}
        /pdf-data
        /invoice
            /revisions
                /{revisionNumber}
    /status-counts

/api/internal/kafka/messages
```

This can be implemented within the existing Spring Boot architecture.

There is no need to introduce an API gateway, additional microservices, new architectural layers or a different persistence framework.

---

# 2. Complete endpoint comparison

For readability, `{id}` represents `{shipmentId}` in the following table.

| # | Controller | Existing endpoint | Proposed endpoint | Success status |
|---|---|---|---|---|
| 1 | Shipment | `POST /shipment` | `POST /api/shipments` | 201 → 201 |
| 2 | Shipment | `GET /shipment/getShipmentById/{id}` | `GET /api/shipments/{id}` | 200 → 200 |
| 3 | Shipment | `GET /shipment/getShipmentListPage` | `GET /api/shipments` | 200 → 200 |
| 4 | Shipment | `GET /shipment/searchShipmentsByCriteria` | `GET /api/shipments?status=...&customerId=...` | 200 empty → 200 with results |
| 5 | Shipment | `PATCH /shipment/{id}/status` | `PATCH /api/shipments/{id}/status` | 204 → 204 |
| 6 | Shipment | `PATCH /shipment/{id}/customer` | `PATCH /api/shipments/{id}/customer` | 204 → 204 |
| 7 | Shipment | `PATCH /shipment/{id}/current-location` | `PATCH /api/shipments/{id}/current-location` | 204 → 204 |
| 8 | Shipment | `GET /shipment/getShipmentPdfDataByShipmentId/{id}` | `GET /api/shipments/{id}/pdf-data` | 200 → 200 |
| 9 | Comment | `POST /comment/addShipmentComment/{id}` | `POST /api/shipments/{id}/comments` | 200 → 201 |
| 10 | Comment | `DELETE /comment/deleteShipmentComment/{commentId}` | `DELETE /api/shipments/{id}/comments/{commentId}` | 200 → 204 |
| 11 | Statistics | `GET /statistics/getShipmentsCountByStatus` | `GET /api/shipments/status-counts` | 200 → 200 |
| 12 | Invoice | `POST /shipments/{id}/invoice` | `POST /api/shipments/{id}/invoice` | 200 → 200 |
| 13 | Invoice | `POST /shipments/{id}/invoice/revisions/{revisionNumber}` | `PUT /api/shipments/{id}/invoice/revisions/{revisionNumber}` | 200 → 201/200 |
| 14 | KafkaTest | `POST /kafka/send?message=...` | `POST /api/internal/kafka/messages` | 200 → 202 |

The proposed API has **13 distinct operations** because listing and searching shipments become one collection endpoint.

The first-revision invoice endpoint remains available to preserve existing functionality.

---

# 3. General API conventions

## 3.1. Use a consistent API prefix

Currently, the service exposes four different root paths.

```text
/shipment
/shipments
/comment
/statistics
/kafka
```

I recommend standardizing business endpoints under:

```text
/api/shipments
```

This is also consistent with conventions already used elsewhere in the project.

```text
invoice-service    /api/invoices/...
report-service     /api/reports/...
```

The `/api` prefix provides a useful separation between the REST API and the static frontend served by `shipment-service`.

I would avoid introducing `/api/v1` at this stage unless independent API version lifecycles or external clients require it. There is currently no obvious need to introduce that additional maintenance obligation.

## 3.2. Use plural resource names

| Avoid | Prefer |
|---|---|
| `/shipment` | `/shipments` |
| `/comment` | `/comments` |
| `/getShipmentById/{id}` | `/shipments/{id}` |
| `/addShipmentComment/{id}` | `/shipments/{id}/comments` |

Plural nouns represent resource collections naturally.

## 3.3. Remove operation names from URLs

The HTTP method already describes the operation.

```http
GET    /api/shipments
GET    /api/shipments/{shipmentId}
POST   /api/shipments
DELETE /api/shipments/{shipmentId}/comments/{commentId}
```

Names such as `getShipmentById`, `addShipmentComment`, `deleteShipmentComment` and `searchShipmentsByCriteria` can remain Java method names where appropriate.

They should disappear from the public URL contract.

## 3.4. Use kebab-case for multiword URL segments

```text
/current-location
/pdf-data
/status-counts
```

Keep the existing camelCase convention for JSON properties and query parameters.

```json
{
  "shipmentName": "Shipment 123",
  "customerId": "..."
}
```

This avoids unnecessary DTO and frontend changes.

---

# 4. ShipmentController

**File:** [ShipmentController.java](shipment-service/src/main/java/com/example/shipment/controller/ShipmentController.java)

This controller requires the most significant API design improvements.

## 4.1. Create shipment

### Existing

```http
POST /shipment
```

### Proposed

```http
POST /api/shipments
```

### Request

Preserve the existing `ShipmentCreateDto`.

```json
{
  "shipmentName": "Electronics shipment",
  "shippingType": "STANDARD",
  "shipmentDescription": "Electronic equipment",
  "customerId": "d780e507-c735-4e22-a890-3ea073fc95c5",
  "currentLocationId": "f40c3640-5973-46a8-b06b-400427b95148",
  "destinationLocationId": "3261bd81-d66b-46c8-a89e-ba833bda4522",
  "assignedCourierId": null,
  "weightKg": 12.5,
  "declaredValue": 1500.00
}
```

Use the existing supported `ShippingType` enum values.

### Response

```http
HTTP/1.1 201 Created
Location: /api/shipments/550e8400-e29b-41d4-a716-446655440000
Content-Type: application/json
```

```json
{
  "shipmentId": "550e8400-e29b-41d4-a716-446655440000",
  "shipmentName": "Electronics shipment"
}
```

### Existing problem

The controller currently constructs the `Location` header using:

```java
URI location = URI.create("/getShipmentById/" + created.shipmentId());
```

However, the actual currently mapped GET endpoint is:

```text
/shipment/getShipmentById/{shipmentId}
```

**The existing `Location` header already points to an unmapped endpoint.**

### Recommendation

Build the location relative to the collection request using Spring's URI builder.

Conceptually:

```java
URI location = ServletUriComponentsBuilder
        .fromCurrentRequest()
        .path("/{shipmentId}")
        .buildAndExpand(created.shipmentId())
        .toUri();
```

Keep `201 Created` and the existing response body.

### Business behaviour to preserve

- Automatic shipment UUID generation.
- Initial `CREATED` status.
- Optional customer, courier and location assignments.
- Shipment creation timestamp.
- Shipment event persistence.
- Kafka `ShipmentCreatedEvent` publication.

None of these require changes for the URL migration.

---

## 4.2. Retrieve shipment details

### Existing

```http
GET /shipment/getShipmentById/{shipmentId}
```

### Proposed

```http
GET /api/shipments/{shipmentId}
```

### Successful response

```http
200 OK
```

```json
{
  "shipmentId": "550e8400-e29b-41d4-a716-446655440000",
  "shipmentName": "Electronics shipment",
  "shipmentStatus": "IN_TRANSIT",
  "shipmentDescription": "Electronic equipment"
}
```

### Existing problem

In [ShipmentService.java](shipment-service/src/main/java/com/example/shipment/service/ShipmentService.java):

```java
public ShipmentDetailsDto getShipmentById(UUID shipmentId) {
    return shipmentRepository.findDtoByShipmentId(shipmentId);
}
```

The repository returns a nullable DTO directly.

```java
ShipmentDetailsDto findDtoByShipmentId(UUID shipmentId);
```

A nonexistent shipment can therefore result in an empty successful response.

### Recommendation

Change the repository return type to:

```java
Optional<ShipmentDetailsDto> findDtoByShipmentId(UUID shipmentId);
```

Handle the missing shipment in the service.

```java
return shipmentRepository.findDtoByShipmentId(shipmentId)
        .orElseThrow(() -> new ShipmentNotFoundException(shipmentId));
```

### Expected behaviour

| Scenario | HTTP status |
|---|---|
| Shipment exists | `200 OK` |
| Shipment does not exist | `404 Not Found` |
| Invalid UUID syntax | `400 Bad Request` |

The project already has `ShipmentNotFoundException`, so no new exception is necessary here.

---

## 4.3. Retrieve shipments and search shipments

### Existing

```http
GET /shipment/getShipmentListPage?page=0&size=5
```

```http
GET /shipment/searchShipmentsByCriteria
```

### Proposed

```http
GET /api/shipments
```

With optional filtering, pagination and sorting parameters.

```http
GET /api/shipments?page=0&size=10
```

```http
GET /api/shipments?status=IN_TRANSIT
```

```http
GET /api/shipments?customerId={customerId}&status=DELIVERED
```

```http
GET /api/shipments?shipmentName=TEST&page=0&size=20&sort=shipmentName,asc
```

### Why combine these endpoints?

Searching and listing are both operations on the shipment collection.

Filtering changes which collection members are returned. It does not require a separate resource.

The existing search endpoint is currently a proof of concept.

```java
ShipmentSearchCriteria shipmentSearchCriteria =
        new ShipmentSearchCriteria();

shipmentSearchCriteria.setShipmentName("TEST");
shipmentSearchCriteria.setStatus(ShipmentStatus.IN_TRANSIT);
```

It then executes the query and prints the results to the console.

```java
shipmentList.forEach(s ->
        System.out.println(
                s.getShipmentName() + " | " + s.getShipmentStatus()
        )
);
```

Consequently:

- The client cannot specify search criteria.
- The endpoint returns no search results.
- The criteria are hard-coded.
- Results are unpaginated.
- JPA entities are retrieved.
- Sorting is unavailable.

The project already contains most of the infrastructure needed to implement this properly.

### Proposed query parameters

| Parameter | Type | Required | Default | Description |
|---|---|---|---|---|
| `page` | Integer | No | `0` | Zero-based page number |
| `size` | Integer | No | `5` | Number of results per page |
| `sort` | String | No | `shipmentDateCreated,desc` | Sort field and direction |
| `status` | ShipmentStatus | No | — | Shipment status |
| `customerId` | UUID | No | — | Assigned customer |
| `courierId` | UUID | No | — | Assigned courier |
| `shipmentName` | String | No | — | Shipment name |
| `weightKg` | Decimal | No | — | Exact shipment weight |
| `declaredValue` | Decimal | No | — | Exact declared value |

These filtering fields already exist in [ShipmentSearchCriteria.java](shipment-service/src/main/java/com/example/shipment/repository/ShipmentSearchCriteria.java).

I recommend preserving their current equality-based filtering semantics initially.

Introducing partial name matching, date ranges or minimum/maximum weight filters could be useful later, but those are additional business features.

### Pagination validation

| Parameter | Proposed validation |
|---|---|
| `page` | Minimum `0` |
| `size` | Minimum `1`, maximum `100` |
| `sort` | Supported fields and directions only |
| UUID filters | Valid UUID syntax |
| `status` | Supported enum value |

The maximum page size of 100 is a proposed operational limit. It should be confirmed against any existing clients requesting larger pages.

### Sorting

The existing service already provides a good deterministic default.

```java
Sort.by(Sort.Direction.DESC, "shipmentDateCreated")
        .and(Sort.by("shipmentId").ascending())
```

Keep this behaviour.

Allow a controlled list of sortable fields, for example:

```text
shipmentDateCreated
shipmentName
shipmentStatus
weightKg
declaredValue
shipmentId
```

Append `shipmentId` as a deterministic secondary sort whenever the primary sort is non-unique.

This prevents inconsistent ordering between pages when multiple shipments have the same creation timestamp or name.

### Response DTO

Currently, the controller returns:

```java
Page<ShipmentListDto>
```

This works, but exposes Spring Data's serialization structure as the public API contract.

I recommend introducing a small generic response DTO.

```java
public record PageResponse<T>(
        List<T> content,
        int number,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {}
```

Example:

```json
{
  "content": [
    {
      "shipmentId": "550e8400-e29b-41d4-a716-446655440000",
      "customerId": "d780e507-c735-4e22-a890-3ea073fc95c5",
      "customerName": "Example Customer",
      "shipmentName": "Electronics shipment",
      "shipmentStatus": "IN_TRANSIT"
    }
  ],
  "number": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

The current frontend already reads `content` and `totalPages`, so those properties should remain unchanged.

### Empty results

Return:

```http
200 OK
```

```json
{
  "content": [],
  "number": 0,
  "size": 10,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
```

An empty collection is a valid result.

### Repository changes

The existing criteria implementation can be extended to:

- Accept a `Pageable`.
- Apply dynamic predicates.
- Apply validated sorting.
- Select `ShipmentListDto` projections.
- Apply pagination at database level.
- Execute a matching count query.
- Preserve shipments without an assigned customer.

The existing Criteria API implementation is sufficient. Introducing QueryDSL, Elasticsearch or another search framework would be unnecessary.

---

## 4.4. Update shipment status

### Existing

```http
PATCH /shipment/{shipmentId}/status
```

### Proposed

```http
PATCH /api/shipments/{shipmentId}/status
```

### Request

```json
{
  "shipmentStatus": "IN_TRANSIT"
}
```

### Response

```http
204 No Content
```

The existing endpoint is already reasonably designed. The URL prefix and pluralization are the main changes.

I recommend keeping the dedicated status operation because changing a shipment status has associated business behaviour.

The service currently:

1. Retrieves the shipment.
2. Checks the current status.
3. Retrieves the event configuration.
4. Updates the status.
5. Creates a shipment history event.
6. Publishes a Kafka event.

Combining this into a generic shipment update endpoint would make those rules easier to bypass accidentally.

### Existing duplicate-status problem

The service currently throws:

```java
throw new IllegalStateException(
        "Shipment already has status: " + newStatus);
```

This exception has no dedicated global handler and can produce `500 Internal Server Error`.

A duplicate status request is an expected business condition.

### Recommendation

To preserve the existing rejection behaviour, introduce a specific exception such as:

```java
ShipmentStatusConflictException
```

Map it to:

```http
409 Conflict
```

Repeated requests must never produce duplicate shipment history entries or duplicate Kafka status-change events.

An alternative is returning `204 No Content` when the requested status is already assigned. That would make retries more convenient, but it changes the current business response semantics, so I would leave it as an explicit future decision.

---

## 4.5. Update shipment customer

### Existing

```http
PATCH /shipment/{shipmentId}/customer
```

### Proposed

```http
PATCH /api/shipments/{shipmentId}/customer
```

### Request

```json
{
  "customerId": "d780e507-c735-4e22-a890-3ea073fc95c5"
}
```

### Response

```http
204 No Content
```

Keep the existing `ShipmentCustomerUpdateDto`.

The identifier in the URL identifies the shipment being modified. The request body specifies the customer being assigned.

This is appropriate relationship modelling.

### Expected errors

| Scenario | HTTP status |
|---|---|
| Missing `customerId` | 400 |
| Malformed UUID | 400 |
| Shipment not found | 404 |
| Customer not found | 404 |

Repeated assignment of the same customer should leave the shipment in the same state.

No customer creation or removal functionality needs to be introduced.

---

## 4.6. Update current location

### Existing

```http
PATCH /shipment/{shipmentId}/current-location
```

### Proposed

```http
PATCH /api/shipments/{shipmentId}/current-location
```

### Request

```json
{
  "locationId": "f40c3640-5973-46a8-b06b-400427b95148"
}
```

### Response

```http
204 No Content
```

Keep `ShipmentLocationUpdateDto` and the existing service logic.

The existing `current-location` naming is already appropriate.

If location history or Kafka events are introduced later, repeated submissions of the same location should avoid creating duplicate events unless that is explicitly required by the business.

---

## 4.7. Retrieve shipment PDF data

### Existing

```http
GET /shipment/getShipmentPdfDataByShipmentId/{shipmentId}
```

### Proposed

```http
GET /api/shipments/{shipmentId}/pdf-data
```

### Response

```http
200 OK
Content-Type: application/json
```

The endpoint returns a JSON representation containing information needed for PDF generation.

Keeping `pdf-data` distinguishes it from an endpoint returning an actual PDF document.

The existing division of responsibilities should remain:

| Service | Responsibility |
|---|---|
| `shipment-service` | Provide shipment and related data |
| `pdf-service` | Generate, store and download PDF documents |

### Existing null-handling problem

Shipment creation allows optional customer and location assignments.

However, the PDF data mapping directly dereferences them.

```java
shipment.getCustomer().getCustomerName()
shipment.getCustomer().getCustomerEmail()
shipment.getCurrentLocation().getLocationName()
shipment.getDestinationLocation().getLocationName()
```

The repository also explicitly uses `LEFT JOIN FETCH`, confirming that these relationships can be absent.

A valid shipment with incomplete relationships can therefore cause a `NullPointerException`.

### Recommendation

Define an explicit contract for incomplete shipments.

My preferred approach is to return nullable fields where the data is genuinely optional, provided the PDF generation logic supports them.

```json
{
  "shipmentId": "550e8400-e29b-41d4-a716-446655440000",
  "shipmentName": "Electronics shipment",
  "customerName": null,
  "customerEmail": null,
  "currentLocation": null,
  "destinationLocation": null,
  "shipmentComments": []
}
```

If PDF generation requires specific fields, return a documented `409 Conflict` for an incomplete shipment instead.

The PDF template and generation requirements should determine which fields are mandatory. The API refactoring should not silently introduce new shipment creation requirements.

### Important compatibility requirement

Preserve:

- `ShipmentPdfDataDto` property names.
- Existing status label representation.
- Existing shipping type representation.
- `ShipmentCommentDto` property names.
- Existing comment ordering.

This endpoint has a direct microservice consumer.

---

# 5. CommentController

**File:** [CommentController.java](shipment-service/src/main/java/com/example/shipment/controller/CommentController.java)

This controller requires changes to resource modelling, request DTOs, validation and response status codes.

## 5.1. Add shipment comment

### Existing

```http
POST /comment/addShipmentComment/{shipmentId}
```

### Proposed

```http
POST /api/shipments/{shipmentId}/comments
```

A comment belongs to a shipment. The nested collection expresses that relationship directly.

### Existing problem

The controller accepts a JPA entity.

```java
@RequestBody ShipmentComment shipmentComment
```

This exposes persistence-related fields to the API boundary, including the association with the shipment and server-managed fields.

The service currently overwrites some of them, but the request contract should only contain client-editable properties.

### Proposed request DTO

```java
public record ShipmentCommentCreateDto(

        @NotBlank
        @Size(max = 255)
        String commentText,

        @Size(max = 255)
        String addedBy,

        boolean priorityAction

) {}
```

The database schema currently defines both `comment_text` and `added_by` as `VARCHAR(255)`.

### Request

```json
{
  "commentText": "Customer requested delivery after 16:00.",
  "addedBy": "Customer Support",
  "priorityAction": true
}
```

The existing frontend already sends this structure.

### Response

```http
201 Created
Location: /api/shipments/{shipmentId}/comments/{commentId}
```

Reuse the existing `ShipmentCommentDto`.

```json
{
  "commentId": "d780e507-c735-4e22-a890-3ea073fc95c5",
  "commentText": "Customer requested delivery after 16:00.",
  "commentDate": "2026-12-21T14:30:00",
  "addedBy": "Customer Support",
  "priorityAction": true
}
```

The server remains responsible for:

- Comment UUID generation.
- Comment creation date.
- Shipment association.

The service method should return the created DTO instead of `void`.

---

## 5.2. Delete shipment comment

### Existing

```http
DELETE /comment/deleteShipmentComment/{commentId}
```

### Proposed

```http
DELETE /api/shipments/{shipmentId}/comments/{commentId}
```

### Response

```http
204 No Content
```

### Important service change

Currently:

```java
shipmentCommentRepository.findById(commentId)
```

With the nested endpoint, the service must verify that the comment belongs to the specified shipment.

For example:

```java
Optional<ShipmentComment>
findByCommentIdAndShipment_ShipmentId(
        UUID commentId,
        UUID shipmentId
);
```

Otherwise, a request such as:

```http
DELETE /api/shipments/{shipmentA}/comments/{commentFromShipmentB}
```

could delete a comment belonging to a different shipment.

### Expected behaviour

| Scenario | HTTP status |
|---|---|
| Comment deleted | 204 |
| Comment does not exist | 404 |
| Comment belongs to another shipment | 404 |
| Invalid UUID | 400 |

Repeated deletion can return `404` after the initial `204`. DELETE remains idempotent because the resulting resource state is unchanged.

### Optional future improvement

The frontend currently retrieves shipment comments through the PDF data endpoint.

A dedicated endpoint would provide a cleaner contract.

```http
GET /api/shipments/{shipmentId}/comments
```

This would allow comments to be retrieved independently of PDF-related data.

I consider this an optional enhancement and have excluded it from the required endpoint migration.

---

# 6. ShipmentStatisticsController

**File:** [ShipmentStatisticsController.java](shipment-service/src/main/java/com/example/shipment/controller/ShipmentStatisticsController.java)

### Existing

```http
GET /statistics/getShipmentsCountByStatus
```

### Proposed

```http
GET /api/shipments/status-counts
```

### Response

```http
200 OK
```

```json
[
  {
    "status": "CREATED",
    "count": 12
  },
  {
    "status": "IN_TRANSIT",
    "count": 7
  },
  {
    "status": "DELIVERED",
    "count": 34
  }
]
```

### Reasoning

The statistics describe the shipment collection.

The proposed URL:

- Identifies the resource being aggregated.
- Removes the `get` action.
- Uses kebab-case.
- Aligns with the existing reporting service naming.

The reporting service already exposes:

```http
GET /api/reports/shipments/status-counts
```

These endpoints should remain separate.

| Endpoint | Data source |
|---|---|
| `GET /api/shipments/status-counts` | Shipment service's operational database |
| `GET /api/reports/shipments/status-counts` | Reporting projection |

There is no need to consolidate these services or change their data ownership.

The existing `ShipmentStatusCountDto`, aggregation query and statistics service can remain unchanged.

---

# 7. ShipmentInvoiceController

**File:** [ShipmentInvoiceController.java](shipment-service/src/main/java/com/example/shipment/controller/ShipmentInvoiceController.java)

This controller already has the most resource-oriented URL structure in the service.

Its main opportunities for improvement concern consistency, idempotency and HTTP response semantics.

## 7.1. Create the initial invoice

### Existing

```http
POST /shipments/{shipmentId}/invoice
```

### Proposed

```http
POST /api/shipments/{shipmentId}/invoice
```

### Response

```http
200 OK
```

```json
{
  "invoiceId": "d780e507-c735-4e22-a890-3ea073fc95c5"
}
```

The existing service maps this operation to revision 1.

```java
return createShipmentInvoice(shipmentId, 1);
```

I recommend keeping this endpoint as a convenience operation for creating or retrieving the initial invoice.

Returning `200 OK` is acceptable for the existing create-or-retrieve behaviour because the service does not currently distinguish newly created invoices from existing ones.

If that distinction becomes available reliably, `201 Created` can be returned for initial creation.

---

## 7.2. Create a specific invoice revision

### Existing

```http
POST /shipments/{shipmentId}/invoice/revisions/{revisionNumber}
```

### Proposed

```http
PUT /api/shipments/{shipmentId}/invoice/revisions/{revisionNumber}
```

### Reasoning

The caller explicitly chooses the identity of the target revision.

```http
PUT /api/shipments/{shipmentId}/invoice/revisions/1
```

```http
PUT /api/shipments/{shipmentId}/invoice/revisions/2
```

The existing business logic already supports:

- Explicit revision numbers.
- Sequential revision allocation.
- Reusing an existing revision UUID.
- Retrying a failed revision.
- Preventing skipped revisions.
- Returning the existing invoice when available.

These characteristics make PUT a reasonable fit for ensuring that a specific revision exists.

Document this as a bodyless request that derives invoice data from the shipment and customer. Existing completed revisions should remain immutable.

### Expected responses

| Scenario | HTTP status |
|---|---|
| Revision created successfully for the first time | 201 |
| Existing completed revision returned | 200 |
| Pending revision successfully retried | 200 |
| Revision number less than 1 | 400 |
| Shipment not found | 404 |
| Previous revision missing | 409 |
| Previous revision pending | 409 |
| Shipment has no assigned customer | 409 |
| Invalid response from invoice-service | 502 |
| Invoice-service unavailable | 503 |
| Invoice-service timeout | 504 |

Returning distinct `201` and `200` responses requires the service to communicate the creation outcome to the controller.

A small internal result record would be sufficient.

```java
public record InvoiceCreationResult(
        InvoiceResponseDto invoice,
        boolean created
) {}
```

The public invoice response body can remain unchanged.

If reliable creation detection is unavailable, preserve the current `200 OK` response temporarily instead of incorrectly returning `201` on every retry.

### Existing functionality that must be preserved

The implementation in [ShipmentInvoiceService.java](shipment-service/src/main/java/com/example/shipment/service/ShipmentInvoiceService.java) contains important behaviour.

```text
Allocate or retrieve revision
        ↓
Commit local transaction
        ↓
Call invoice-service
        ↓
Mark revision COMPLETED
```

If the remote call fails, the revision remains `PENDING`.

The following should remain unchanged:

- Shipment row locking during revision allocation.
- Stable revision UUID across retries.
- Sequential revision validation.
- Separate local transactions.
- Remote HTTP calls outside the allocation transaction.
- Pending revisions after remote failure.
- Existing invoice-service integration.
- Separate invoices for separate revisions.

The REST API refactoring should preserve these transaction boundaries.

### Existing concurrency limitation

In `invoice-service`, the invoice creation logic performs a lookup followed by an insert.

The database has a unique constraint on `shipment_invoice_revision_id`, which prevents duplicate persisted invoices for the same revision.

Nevertheless, two concurrent requests can both observe that the invoice does not exist before either inserts it.

One request may consequently fail with a uniqueness violation.

The invoice service should handle this specific race by retrieving the winning invoice after the failed transaction has rolled back.

This also needs a concurrency test confirming that only one invoice creation event is published.

This is a targeted reliability improvement, independent of the endpoint rename.

### Alternative with the smallest implementation change

If the team wants to minimize changes during the first migration, retaining POST for explicit invoice revisions is also defensible.

POST operations can implement business-level idempotency.

My preference is PUT once repeated requests and creation outcomes are covered by integration tests.

---

# 8. KafkaTestController

**File:** [KafkaTestController.java](shipment-service/src/main/java/com/example/shipment/controller/KafkaTestController.java)

### Existing

```http
POST /kafka/send?message=Hello
```

### Proposed

```http
POST /api/internal/kafka/messages
```

### Request

```json
{
  "message": "Hello"
}
```

### Response

```http
202 Accepted
```

### Proposed DTO

```java
public record KafkaTestMessageDto(
        @NotBlank String message
) {}
```

### Reasoning

The message is the content of the operation and belongs in the request body.

Moving it out of the query string also reduces unnecessary exposure through URL logging and avoids URL encoding and length issues.

The existing `TestKafkaProducer` calls:

```java
kafkaTemplate.send("test-topic", message);
```

The controller does not wait for broker acknowledgement.

`202 Accepted` therefore communicates the asynchronous nature of the operation more accurately than an empty `200 OK`.

The response should represent submission to the producer, without claiming confirmed Kafka delivery.

### Production exposure

This is a diagnostic endpoint.

I recommend eventually restricting it through an appropriate development profile or configuration setting, for example:

```java
@Profile({"local", "dev"})
```

The frontend Kafka test panel must follow the same availability rules.

Because disabling this endpoint changes current availability, I would treat that as a separate deployment decision. Renaming a path to `/internal` alone does not enforce access control.

---

# 9. Path variables vs request parameters

The service should follow a consistent rule.

| Information | Preferred location | Example |
|---|---|---|
| Resource identifier | Path variable | `/shipments/{shipmentId}` |
| Parent resource identifier | Path variable | `/shipments/{shipmentId}/comments` |
| Nested resource identifier | Path variable | `/comments/{commentId}` |
| Invoice revision number | Path variable | `/revisions/{revisionNumber}` |
| Filtering | Query parameter | `?status=DELIVERED` |
| Pagination | Query parameter | `?page=0&size=10` |
| Sorting | Query parameter | `?sort=shipmentName,asc` |
| New shipment properties | Request body | `ShipmentCreateDto` |
| New relationship assignment | Request body | `{"customerId":"..."}` |
| Status update | Request body | `{"shipmentStatus":"DELIVERED"}` |
| Comment content | Request body | `ShipmentCommentCreateDto` |
| Kafka message | Request body | `KafkaTestMessageDto` |

For example, retrieving all shipments belonging to a customer can be expressed naturally as:

```http
GET /api/shipments?customerId={customerId}
```

An additional endpoint such as the following is unnecessary unless the service later exposes customer resources independently.

```http
GET /api/customers/{customerId}/shipments
```

Keeping filtering on the shipment collection reduces duplicate endpoint contracts.

---

# 10. Request and response DTO review

The project already uses DTOs in most places, so I would retain the current approach.

| DTO | Current purpose | Recommendation |
|---|---|---|
| `ShipmentCreateDto` | Create shipment | Keep and extend validation |
| `ShipmentDto` | Creation response | Keep, optionally rename internally to `ShipmentCreatedDto` |
| `ShipmentDetailsDto` | Shipment details | Keep |
| `ShipmentListDto` | Shipment list projection | Keep |
| `ShipmentStatusUpdateDto` | Status update | Keep |
| `ShipmentCustomerUpdateDto` | Customer assignment | Keep |
| `ShipmentLocationUpdateDto` | Location assignment | Keep |
| `ShipmentStatusCountDto` | Status aggregation | Keep |
| `ShipmentCommentDto` | Comment response | Reuse for comment creation response |
| `ShipmentPdfDataDto` | PDF generation data | Keep JSON contract stable |
| `CreateInvoiceRequestDto` | Outgoing invoice-service request | Keep |
| `InvoiceResponseDto` | Invoice response | Keep |
| `ShipmentComment` entity | Incoming comment request | Replace with request DTO |
| `ShipmentSearchCriteria` | Repository search criteria | Reuse internally or map from validated query DTO |

### Proposed new DTOs

| DTO | Purpose |
|---|---|
| `ShipmentCommentCreateDto` | Validated comment request |
| `ShipmentSearchRequestDto` | Validated collection filters |
| `PageResponse<T>` | Stable pagination response |
| `KafkaTestMessageDto` | Validated Kafka message request |
| `InvoiceCreationResult` | Internal creation outcome, if distinguishing 201/200 |

Spring's `ProblemDetail` can provide the standard error representation without introducing a large custom error DTO hierarchy.

I would avoid creating separate DTOs for every existing operation if the current DTO already describes the contract correctly.

---

# 11. Validation

## 11.1. Shipment creation

The current `ShipmentCreateDto` already contains useful validation.

```java
@NotBlank
String shipmentName

@NotNull
ShippingType shippingType

@DecimalMin("0.001")
BigDecimal weightKg

@DecimalMin("0.00")
BigDecimal declaredValue
```

However, some database constraints are currently missing from the API boundary.

Based on the existing [shipment-database.sql](shipment-service/src/main/resources/sql/shipment-database.sql), I recommend the following.

| Field | Database constraint | Proposed validation |
|---|---|---|
| `shipmentName` | `VARCHAR(255)` | `@NotBlank @Size(max = 255)` |
| `shippingType` | Required | `@NotNull` |
| `shipmentDescription` | `VARCHAR(1000)` | `@Size(max = 1000)` |
| `weightKg` | `NUMERIC(10,3)` | `@DecimalMin("0.001") @Digits(integer = 7, fraction = 3)` |
| `declaredValue` | `NUMERIC(12,2)` | `@DecimalMin("0.00") @Digits(integer = 10, fraction = 2)` |
| `customerId` | Nullable | Optional valid UUID |
| `currentLocationId` | Nullable | Optional valid UUID |
| `destinationLocationId` | Nullable | Optional valid UUID |
| `assignedCourierId` | Nullable | Optional valid UUID |

These limits allow validation errors to be returned before attempting database persistence.

## 11.2. Comment creation

| Field | Validation |
|---|---|
| `commentText` | Required, nonblank, maximum 255 characters |
| `addedBy` | Optional, maximum 255 characters |
| `priorityAction` | Boolean |

## 11.3. Invoice creation

Keep the existing positive revision validation.

```java
@Positive
@PathVariable int revisionNumber
```

Retain service-level validation as well because the service is directly exercised by unit tests and can be called from other Java code.

## 11.4. Query parameters

Validate pagination and sorting before constructing `PageRequest`.

Currently, invalid page values can result in an `IllegalArgumentException` from Spring Data, which is not handled explicitly by the existing exception handler.

Examples that should return `400 Bad Request`:

```http
GET /api/shipments?page=-1
```

```http
GET /api/shipments?size=0
```

```http
GET /api/shipments?size=1000000
```

```http
GET /api/shipments?sort=unknownField,asc
```

```http
GET /api/shipments?status=UNKNOWN_STATUS
```

---

# 12. Error handling

**File:** [GlobalExceptionHandler.java](shipment-service/src/main/java/com/example/shipment/exception/GlobalExceptionHandler.java)

The project already uses `@RestControllerAdvice`, which is a good starting point.

The current handler covers:

- `ShipmentNotFoundException`
- `ShipmentCommentNotFoundException`
- `CustomerNotFoundException`
- `CourierNotFoundException`
- `LocationNotFoundException`
- `EventConfigurationException`

However, it returns plain strings.

```java
ResponseEntity<String>
```

Other errors are handled by default Spring mechanisms or propagated directly.

Consequently, clients can receive several different error structures depending on the failure.

## 12.1. Proposed standard error response

Use Spring's `ProblemDetail` and the RFC 9457 problem details format.

Example:

```http
HTTP/1.1 404 Not Found
Content-Type: application/problem+json
```

```json
{
  "type": "urn:shipment:error:shipment-not-found",
  "title": "Shipment not found",
  "status": 404,
  "detail": "Shipment with the requested identifier does not exist.",
  "instance": "/api/shipments/550e8400-e29b-41d4-a716-446655440000",
  "code": "SHIPMENT_NOT_FOUND"
}
```

### Validation error example

```json
{
  "type": "urn:shipment:error:validation",
  "title": "Request validation failed",
  "status": 400,
  "detail": "One or more request fields are invalid.",
  "instance": "/api/shipments",
  "code": "VALIDATION_FAILED",
  "errors": [
    {
      "field": "shipmentName",
      "message": "must not be blank"
    },
    {
      "field": "weightKg",
      "message": "must be greater than or equal to 0.001"
    }
  ]
}
```

The frontend already reads `data.detail` when handling failed responses, so the proposed structure is largely compatible with it.

## 12.2. Recommended exception mapping

| Condition | Current behaviour | Proposed status |
|---|---|---|
| Shipment not found | 404 or empty response | 404 |
| Customer not found | 404 | 404 |
| Courier not found | 404 | 404 |
| Location not found | 404 | 404 |
| Comment not found | 404 | 404 |
| Invalid UUID | Framework default | 400 |
| Invalid enum | Framework default | 400 |
| Malformed JSON | Framework default | 400 |
| DTO validation failure | Framework default | 400 |
| Invalid pagination | Unhandled exception possible | 400 |
| Invalid sorting | Unhandled exception possible | 400 |
| Duplicate shipment status | `IllegalStateException` | 409 |
| Invalid revision number | 400 | 400 |
| Skipped invoice revision | 409 | 409 |
| Previous revision pending | 409 | 409 |
| Missing customer for invoicing | `NullPointerException` | 409 |
| Missing required PDF data | `NullPointerException` possible | Explicit nullable response or 409 |
| Invalid invoice-service response | `IllegalStateException` | 502 |
| Invoice-service unavailable | Unhandled client exception | 503 |
| Invoice-service timeout | Unhandled client exception | 504 |
| Missing event configuration | 500 | 500 |
| Unexpected internal failure | 500 | 500 |

## 12.3. Avoid generic exception mappings

I would avoid mapping every `IllegalStateException` to `409 Conflict`.

The current service uses that exception for different situations, including both business conflicts and configuration failures.

Introduce specific exceptions only where meaningful.

Examples:

```text
ShipmentStatusConflictException
ShipmentInvoiceCustomerRequiredException
InvoiceServiceUnavailableException
InvalidInvoiceServiceResponseException
```

The existing `EventConfigurationException` can also be reused when the `CREATED` event configuration is absent.

Internal configuration details, stack traces and downstream exception bodies should remain in server logs.

---

# 13. Idempotency review

Idempotency is especially important in this project because shipment operations can produce Kafka events and trigger processing in other microservices.

| Operation | Current behaviour | Recommendation |
|---|---|---|
| GET shipment | Read-only | Preserve |
| GET shipment collection | Read-only | Preserve |
| GET statistics | Read-only | Preserve |
| GET PDF data | Read-only | Preserve |
| POST shipment | Creates a new UUID on every request | Consider idempotency key |
| PATCH status | Rejects duplicate status with generic exception | Return explicit 409 and prevent duplicate events |
| PATCH customer | Reassigns customer | Preserve same-state behaviour |
| PATCH location | Reassigns location | Preserve same-state behaviour |
| POST comment | Creates a new comment on every request | Consider idempotency key |
| DELETE comment | Deletes once, subsequent request fails | Preserve 204/404 semantics |
| POST initial invoice | Reuses revision 1 | Preserve |
| PUT invoice revision | Existing revision UUID reused | Strengthen concurrent retry handling |
| POST Kafka message | Publishes each request | Keep intentionally repeatable |

## 13.1. Shipment creation

Consider the following situation:

1. The frontend submits a shipment.
2. The service persists it.
3. A Kafka event is published.
4. The HTTP response is lost.
5. The frontend retries.

The current implementation generates a new UUID.

```java
UUID.randomUUID()
```

The retry can therefore create a second shipment and a second creation event.

### Suggested future improvement

Support an optional header.

```http
POST /api/shipments
Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000
```

Expected behaviour:

- First request creates the shipment.
- Identical retry returns the original result.
- Reusing the key with a different payload returns `409 Conflict`.
- Concurrent requests with the same key cannot create duplicate shipments.

A reliable implementation requires persistent, atomic deduplication.

That likely involves a database constraint or a small persistence table, so I would schedule it separately from the REST naming refactoring.

## 13.2. Status changes

The existing duplicate-status check is valuable and should be retained.

However, two concurrent transactions can potentially read the same old status before either commits.

If duplicate status events must be prevented under concurrent updates, evaluate a targeted shipment row lock or optimistic concurrency control.

This should be driven by concurrency tests and business requirements. It does not justify a broader architecture redesign.

## 13.3. Invoice creation

The existing revision UUID mechanism is the strongest idempotency implementation in the service.

Preserve it.

The remaining improvement is handling the concurrent check-and-insert race in `invoice-service`.

## 13.4. Kafka delivery

HTTP idempotency and Kafka delivery guarantees are separate concerns.

The REST changes should preserve the existing Kafka event contracts and avoid intentionally republishing events on ordinary retries.

They cannot guarantee atomic database persistence and Kafka delivery by themselves.

I would leave larger messaging reliability changes outside this refactoring.

---

# 14. Complete project impact analysis

## 14.1. Shipment-service backend

The following paths are relative to:

```text
shipment-service/src/main/java/com/example/shipment/
```

### Controllers

| File | Required changes |
|---|---|
| [controller/ShipmentController.java](shipment-service/src/main/java/com/example/shipment/controller/ShipmentController.java) | Change base path, resource mappings, collection filters, pagination, sorting and creation Location |
| [controller/CommentController.java](shipment-service/src/main/java/com/example/shipment/controller/CommentController.java) | Nested mappings, request DTO, validation, 201 and 204 responses |
| [controller/ShipmentStatisticsController.java](shipment-service/src/main/java/com/example/shipment/controller/ShipmentStatisticsController.java) | Change statistics URL |
| [controller/ShipmentInvoiceController.java](shipment-service/src/main/java/com/example/shipment/controller/ShipmentInvoiceController.java) | Add API prefix, revision PUT mapping and response handling |
| [controller/KafkaTestController.java](shipment-service/src/main/java/com/example/shipment/controller/KafkaTestController.java) | Change mapping, request DTO and 202 response |

### Services

| File | Required changes |
|---|---|
| [service/ShipmentService.java](shipment-service/src/main/java/com/example/shipment/service/ShipmentService.java) | Missing shipment handling, combined filtering and pagination, duplicate status exception, PDF null handling |
| [service/CommentService.java](shipment-service/src/main/java/com/example/shipment/service/CommentService.java) | Accept request DTO, map entity, return DTO, verify shipment ownership during deletion |
| [service/ShipmentInvoiceService.java](shipment-service/src/main/java/com/example/shipment/service/ShipmentInvoiceService.java) | Explicit missing customer handling, downstream errors, optional creation outcome |
| [service/ShipmentStatisticsService.java](shipment-service/src/main/java/com/example/shipment/service/ShipmentStatisticsService.java) | No business logic change required |

### Repositories

| File | Required changes |
|---|---|
| [repository/ShipmentRepository.java](shipment-service/src/main/java/com/example/shipment/repository/ShipmentRepository.java) | Optional details projection and collection query integration |
| [repository/ShipmentSearchCriteria.java](shipment-service/src/main/java/com/example/shipment/repository/ShipmentSearchCriteria.java) | Integrate validated search parameters |
| [repository/ShipmentSearchByCriteriaRepository.java](shipment-service/src/main/java/com/example/shipment/repository/ShipmentSearchByCriteriaRepository.java) | Paginated DTO projection contract |
| [repository/ShipmentSearchByCriteriaRepositoryImpl.java](shipment-service/src/main/java/com/example/shipment/repository/ShipmentSearchByCriteriaRepositoryImpl.java) | Pagination, sorting, DTO projection and count query |
| [repository/ShipmentCommentRepository.java](shipment-service/src/main/java/com/example/shipment/repository/ShipmentCommentRepository.java) | Find comment by both shipment ID and comment ID |
| [repository/ShipmentInvoiceRevisionRepository.java](shipment-service/src/main/java/com/example/shipment/repository/ShipmentInvoiceRevisionRepository.java) | Existing revision lookup can remain |

### DTOs, exception handling and integration

| File or directory | Required changes |
|---|---|
| [dto/shipment/ShipmentCreateDto.java](shipment-service/src/main/java/com/example/shipment/dto/shipment/ShipmentCreateDto.java) | Add database-compatible validation |
| [dto/shipment/ShipmentCommentDto.java](shipment-service/src/main/java/com/example/shipment/dto/shipment/ShipmentCommentDto.java) | Reuse as creation response |
| `dto/shipment/ShipmentCommentCreateDto.java` | New validated request DTO |
| `dto/shipment/ShipmentSearchRequestDto.java` | New validated search parameters |
| `dto/common/PageResponse.java` | New stable pagination contract |
| `dto/kafka/KafkaTestMessageDto.java` | New Kafka test request DTO |
| [exception/GlobalExceptionHandler.java](shipment-service/src/main/java/com/example/shipment/exception/GlobalExceptionHandler.java) | Standardize problem details and mappings |
| `exception/` | Add specific business exceptions where needed |
| [client/InvoiceRestClient.java](shipment-service/src/main/java/com/example/shipment/client/InvoiceRestClient.java) | Translate downstream communication failures |
| [kafka/TestKafkaProducer.java](shipment-service/src/main/java/com/example/shipment/kafka/TestKafkaProducer.java) | Review asynchronous submission error handling |

The shipment entity, existing customer and location entities, Kafka event DTOs and database schema do not need modification for the core endpoint migration.

---

## 14.2. Frontend

**The frontend is directly affected by almost every endpoint change.**

Main file:

[shipment-service/src/main/resources/static/js/app.js](shipment-service/src/main/resources/static/js/app.js)

I found the following direct API calls.

| Line | Function or handler | Required change |
|---|---|---|
| 19–23 | `request()` | Preserve existing `detail` support, add field validation errors if desired |
| 30 | `loadShipments()` | Use `/api/shipments?page=...&size=...` |
| 32 | `loadStats()` | Use `/api/shipments/status-counts` |
| 33 | `openShipment()` | Use `/api/shipments/{id}` |
| 43 | `update-status-form` | Change PATCH URL |
| 44 | `update-customer-form` | Change PATCH URL |
| 44 | `update-location-form` | Change PATCH URL |
| 45 | `add-comment-form` | Use nested comments URL and accept 201 |
| 46 | `create-invoice-btn` | Change revision URL and POST to PUT |
| 47 | `load-pdf-data-btn` | Change PDF data URL |
| 49 | `createShipment()` | Use `POST /api/shipments` |
| 61 | `sendKafka()` | Send JSON body to new URL |
| 63 | `delete-comment` | Include both shipment ID and comment ID |

### Example frontend changes

Current:

```javascript
await request(
    'shipment',
    `/shipment/getShipmentById/${id}`
);
```

Proposed:

```javascript
await request(
    'shipment',
    `/api/shipments/${id}`
);
```

Current:

```javascript
await request(
    'shipment',
    `/comment/deleteShipmentComment/${id}`,
    { method: 'DELETE' }
);
```

Proposed:

```javascript
await request(
    'shipment',
    `/api/shipments/${state.selectedShipment}/comments/${id}`,
    { method: 'DELETE' }
);
```

The selected shipment should reliably match the shipment that rendered the comment. Storing both identifiers on the delete button would also avoid stale selection problems.

Current:

```javascript
await request(
    'shipment',
    `/kafka/send?message=${encodeURIComponent(message)}`,
    { method: 'POST' }
);
```

Proposed:

```javascript
await request(
    'shipment',
    '/api/internal/kafka/messages',
    {
        method: 'POST',
        body: { message }
    }
);
```

### Additional frontend files

| File | Impact |
|---|---|
| [static/index.html](shipment-service/src/main/resources/static/index.html) | Optional filtering and sorting controls, matching input constraints, Kafka panel availability |
| [static/css/style.css](shipment-service/src/main/resources/static/css/style.css) | No required changes unless new controls are added |
| [resources/README.md](shipment-service/src/main/resources/README.md) | Update endpoint table, invoice revision instructions and error examples |

The existing frontend request helper already checks `response.ok`, supports empty responses and reads `data.detail`.

Consequently, it can accommodate `201`, `202`, `204` and Problem Details without a fundamental redesign.

---

## 14.3. PDF-service

**This is the only direct server-to-server HTTP consumer of shipment-service endpoints I found in the repository.**

### Mandatory change

[ShipmentClient.java](pdf-service/src/main/java/com/example/pdf/client/ShipmentClient.java), line 25.

Current:

```java
.uri("/shipment/getShipmentPdfDataByShipmentId/{shipmentId}",
        shipmentId)
```

Proposed:

```java
.uri("/api/shipments/{shipmentId}/pdf-data",
        shipmentId)
```

If this client is not updated alongside the endpoint migration, PDF generation will fail.

### Additional affected components

| File | Impact |
|---|---|
| [client/ShipmentClient.java](pdf-service/src/main/java/com/example/pdf/client/ShipmentClient.java) | Mandatory URL update |
| [service/ShipmentPdfGenerationService.java](pdf-service/src/main/java/com/example/pdf/service/ShipmentPdfGenerationService.java) | Verify handling of nullable fields and downstream errors |
| [dto/ShipmentPdfDataDto.java](pdf-service/src/main/java/com/example/pdf/dto/ShipmentPdfDataDto.java) | Preserve compatibility with shipment-service response |
| [dto/ShipmentCommentDto.java](pdf-service/src/main/java/com/example/pdf/dto/ShipmentCommentDto.java) | Preserve comment response compatibility |
| `AsyncPdfWorker` | Regression-test failed and successful generation |
| [application.yaml](pdf-service/src/main/resources/application.yaml) | Existing base URL can remain unchanged |

The following configuration points to the service host, so the proposed endpoint path changes do not require changing it.

```yaml
base-url: ${SHIPMENT_SERVICE_URL:http://localhost:8080}
```

### Required regression scenarios

- Existing shipment with complete data.
- Shipment with comments.
- Shipment without comments.
- Shipment with optional relationships missing.
- Unknown shipment.
- Shipment-service unavailable.
- Successful PDF generation and download.

---

## 14.4. Invoice-service

The integration direction is:

```text
shipment-service
        |
        | POST /api/invoices/createInvoice
        v
invoice-service
```

The invoice service does not directly consume the shipment-service REST endpoints reviewed here.

The outgoing request is implemented in:

[InvoiceRestClient.java](shipment-service/src/main/java/com/example/shipment/client/InvoiceRestClient.java)

```java
.uri("/api/invoices/createInvoice")
```

Changing the public shipment invoice revision endpoint from POST to PUT does not require changing this outgoing request.

The two HTTP operations belong to separate API contracts.

### Potential targeted improvements

| File | Impact |
|---|---|
| [InvoiceService.java](invoice-service/src/main/java/com/example/invoicing/service/InvoiceService.java) | Handle concurrent duplicate revision creation |
| [InvoiceRepository.java](invoice-service/src/main/java/com/example/invoicing/repository/InvoiceRepository.java) | Existing revision UUID lookup can be reused |
| [Invoice.java](invoice-service/src/main/java/com/example/invoicing/model/Invoice.java) | Preserve revision UUID identity |
| [CreateInvoiceRequestDto.java](invoice-service/src/main/java/com/example/invoicing/dto/CreateInvoiceRequestDto.java) | No required contract changes |
| Invoice database schema | Existing revision UUID uniqueness constraint should remain |

The invoice-service endpoint itself also uses an action-based name, `/createInvoice`.

For consistency, a future invoice-service review could consider `POST /api/invoices`. I would keep that outside the current shipment-service refactoring.

---

## 14.5. Report-service

No direct shipment-service HTTP call was found.

The reporting service consumes event-driven shipment information and exposes its own REST API.

Relevant controller:

[ReportsController.java](report-service/src/main/java/com/example/reports/controller/ReportsController.java)

Its endpoints remain:

```http
GET /api/reports/shipments
GET /api/reports/shipments/status-counts
```

### Required compatibility

Preserve existing Kafka event structures and publication behaviour.

```text
ShipmentCreatedEvent
ShipmentStatusChangedEvent
```

Regression-test that:

- Shipment creation continues updating the reporting projection.
- Valid status changes continue updating the projection.
- Duplicate status requests do not create duplicate history or unnecessary reporting events.

There are no mandatory report-service source changes for the URL migration.

---

## 14.6. Notification-service

No direct shipment-service REST endpoint consumer was found.

The existing event contracts should remain unchanged.

The notification service should be included in integration regression testing for shipment and invoice events.

No mandatory notification-service source changes are required.

---

## 14.7. Configuration and infrastructure

| File | Required change |
|---|---|
| `docker-compose-full.yaml` | None for path changes |
| `docker-compose-kafka.yaml` | None |
| `shipment-service/Dockerfile` | None |
| `shipment-service/src/main/resources/application.yml` | None unless configuring diagnostic endpoints or limits |
| `pdf-service/src/main/resources/application.yaml` | None for base URL |
| Root `pom.xml` | None |
| `shipment-service/pom.xml` | Existing validation and Spring dependencies should be reused |
| Existing database SQL scripts | None for the core REST migration |
| Existing CORS configuration | None for same-host path changes |

No port, hostname, Kafka topic or database changes are required for the proposed core API redesign.

---

# 15. Test impact analysis

The repository has substantially more service-level tests than REST contract tests.

The existing shipment controller test covers shipment detail retrieval.

## 15.1. Existing tests

| Test file | Impact |
|---|---|
| [ShipmentControllerTest.java](shipment-service/src/test/java/com/example/shipment/controller/ShipmentControllerTest.java) | Mandatory URL update and additional endpoint tests |
| [ShipmentServiceTest.java](shipment-service/src/test/java/com/example/shipment/service/ShipmentServiceTest.java) | Extend coverage for search, missing shipment, PDF handling and status conflicts |
| [ShipmentInvoiceServiceTest.java](shipment-service/src/test/java/com/example/shipment/service/ShipmentInvoiceServiceTest.java) | Preserve existing revision tests, adapt result type if introduced |
| [ShipmentStatisticsServiceTest.java](shipment-service/src/test/java/com/example/shipment/service/ShipmentStatisticsServiceTest.java) | Existing service tests should remain valid |
| [ShipmentRepositoryTest.java](shipment-service/src/test/java/com/example/shipment/repository/ShipmentRepositoryTest.java) | Extend projection, filtering, sorting and pagination coverage |
| [ShipmentTest.java](shipment-service/src/test/java/com/example/shipment/model/ShipmentTest.java) | No mandatory changes |
| [ShipmentServiceApplicationTests.java](shipment-service/src/test/java/com/example/shipment/ShipmentServiceApplicationTests.java) | Run as context regression test |
| [PdfServiceApplicationTests.java](pdf-service/src/test/java/com/example/PdfServiceApplicationTests.java) | Run as context regression test |
| [Report-service application test](report-service/src/test/java/com/example/report/PdfServiceApplicationTests.java) | Run as context regression test |

### Existing test that directly breaks

In `ShipmentControllerTest.java`, line 45:

```java
mockMvc.perform(get(
        "/shipment/getShipmentById/{shipmentId}",
        shipmentId
))
```

Must become:

```java
mockMvc.perform(get(
        "/api/shipments/{shipmentId}",
        shipmentId
))
```

This is the existing hard-coded shipment endpoint reference I found in the test sources.

## 15.2. Proposed controller tests

### ShipmentControllerTest

| Test scenario | Expected result |
|---|---|
| Create valid shipment | 201 |
| Creation Location resolves to shipment | 201 followed by 200 |
| Missing shipment name | 400 |
| Invalid shipping type | 400 |
| Invalid weight | 400 |
| Oversized description | 400 |
| Retrieve existing shipment | 200 |
| Retrieve nonexistent shipment | 404 |
| Invalid shipment UUID | 400 |
| Retrieve shipment collection | 200 |
| Empty shipment collection | 200 with empty content |
| Filter shipments by status | 200 with matching results |
| Filter by multiple criteria | 200 with matching results |
| Negative page | 400 |
| Excessive page size | 400 |
| Unsupported sort property | 400 |
| Update status | 204 |
| Duplicate status | 409 |
| Update customer | 204 |
| Update current location | 204 |
| Retrieve PDF data | 200 |
| Missing optional PDF relationships | Documented response |

### New CommentControllerTest

```text
POST valid comment                       → 201
POST blank comment                       → 400
POST oversized comment                   → 400
POST comment for unknown shipment        → 404
DELETE existing comment                  → 204
DELETE unknown comment                   → 404
DELETE comment belonging to another ID   → 404
```

### New ShipmentInvoiceControllerTest

```text
POST initial invoice                     → 200
PUT new revision                         → 201
PUT existing revision                    → 200
PUT invalid revision                     → 400
PUT skipped revision                     → 409
PUT revision with pending predecessor    → 409
PUT invoice without customer             → 409
Invoice-service unavailable              → 503
Invoice-service timeout                  → 504
```

### New ShipmentStatisticsControllerTest

```text
GET status counts                        → 200
GET status counts without shipments      → 200 []
```

### New KafkaTestControllerTest

```text
POST valid message                       → 202
POST blank message                       → 400
POST malformed JSON                      → 400
```

### New GlobalExceptionHandler tests

Verify:

- HTTP status.
- `application/problem+json` media type.
- Stable error code.
- Human-readable detail.
- Validation field names.
- Absence of internal exception details.

## 15.3. Repository tests

Add tests for:

- Empty and nonempty search results.
- Combined criteria.
- Correct total count.
- Database-level pagination.
- Ascending and descending sorting.
- Stable ordering when timestamps are equal.
- Shipments without a customer.
- Comment lookup by shipment and comment ID.
- Missing shipment detail projection.

## 15.4. Microservice integration tests

| Integration | Recommended test |
|---|---|
| `pdf-service → shipment-service` | Verify exact URL, response deserialization and error handling |
| `shipment-service → invoice-service` | Verify unchanged outgoing request and revision UUID |
| `invoice-service` | Concurrent creation of the same revision |
| `shipment-service → Kafka` | Exactly one expected publication per accepted status change under tested conditions |
| `Kafka → report-service` | Projection still updates correctly |
| `Kafka → notification-service` | Existing notification flow continues working |

Spring's existing MockMvc and HTTP client testing facilities should be sufficient for most contract tests.

There is no need to introduce a separate testing platform specifically for this refactoring.

---

# 16. Recommended implementation order

I would split the work into independently reviewable changes.

## Phase 1 — Correct existing API defects

**Priority: Critical**

- Fix the shipment creation `Location` header.
- Return 404 for nonexistent shipment details.
- Handle duplicate shipment status explicitly.
- Handle missing customer during invoice creation.
- Resolve PDF relationship null handling.
- Add regression tests for these cases.

These improvements address existing correctness problems independently of URL conventions.

## Phase 2 — Standardize endpoint URLs

**Priority: High**

- Introduce `/api/shipments`.
- Rename action-based endpoints.
- Standardize nested resource paths.
- Update frontend API calls.
- Update `pdf-service` HTTP client.
- Update REST tests.
- Update README endpoint documentation.

For independently deployed services, temporarily support the old paths while migrating clients.

Spring supports multiple mappings, or small compatibility methods can delegate to the same service implementation.

The old invoice POST endpoint should similarly delegate to the new revision operation during migration.

Remove compatibility mappings after all consumers have migrated.

## Phase 3 — Improve collection retrieval

**Priority: High**

- Replace the search proof of concept.
- Combine listing and filtering.
- Validate pagination.
- Support controlled sorting.
- Introduce stable page responses.
- Add repository and controller tests.

## Phase 4 — Standardize DTOs and errors

**Priority: High**

- Replace the comment entity request with a DTO.
- Introduce the Kafka message DTO.
- Extend validation.
- Implement Problem Details.
- Update the frontend validation display.
- Add exception handler coverage.

## Phase 5 — Strengthen idempotency

**Priority: Medium to high**

- Introduce explicit invoice revision PUT semantics.
- Handle invoice creation concurrency.
- Verify duplicate status behaviour.
- Review concurrent shipment updates.
- Consider persistent idempotency keys for shipment and comment creation.

This phase should be isolated because it changes retry and concurrency behaviour beyond the URL refactoring.

---

# 17. Final recommended API contract

After implementing the core recommendations, the shipment-service API would expose the following operations.

| Method | Endpoint | Purpose | Success |
|---|---|---|---|
| POST | `/api/shipments` | Create shipment | 201 |
| GET | `/api/shipments` | List, filter, paginate and sort shipments | 200 |
| GET | `/api/shipments/{shipmentId}` | Retrieve shipment details | 200 |
| PATCH | `/api/shipments/{shipmentId}/status` | Update shipment status | 204 |
| PATCH | `/api/shipments/{shipmentId}/customer` | Assign customer | 204 |
| PATCH | `/api/shipments/{shipmentId}/current-location` | Update current location | 204 |
| GET | `/api/shipments/{shipmentId}/pdf-data` | Retrieve PDF generation data | 200 |
| POST | `/api/shipments/{shipmentId}/comments` | Add shipment comment | 201 |
| DELETE | `/api/shipments/{shipmentId}/comments/{commentId}` | Delete shipment comment | 204 |
| GET | `/api/shipments/status-counts` | Retrieve shipment counts grouped by status | 200 |
| POST | `/api/shipments/{shipmentId}/invoice` | Create or retrieve first invoice | 200 |
| PUT | `/api/shipments/{shipmentId}/invoice/revisions/{revisionNumber}` | Ensure a specific invoice revision exists | 201/200 |
| POST | `/api/internal/kafka/messages` | Submit a diagnostic Kafka message | 202 |

## 18. What I would explicitly leave unchanged

To preserve the existing functionality and avoid unnecessary architectural changes:

- Existing microservice boundaries.
- Existing shipment entity model.
- Existing database relationships.
- Existing shipment status values and business rules.
- Existing Kafka topics and event payloads.
- Existing invoice revision allocation mechanism.
- Existing invoice transaction boundaries.
- Existing PDF generation responsibility.
- Existing reporting projection.
- Existing frontend technology.
- Existing DTO property names where compatible.
- Existing Criteria API implementation approach.
- Existing dedicated status, customer and location update operations.

I would also avoid adding generic shipment PUT, DELETE or cancellation endpoints because the current business functionality does not define those operations.

---

## Conclusion

The highest-value changes are:

1. **Standardize all shipment endpoints under `/api/shipments`.**
2. **Combine shipment listing and searching into one paginated collection endpoint.**
3. **Model shipment comments as nested resources and stop accepting JPA entities directly.**
4. **Correct existing HTTP status codes and missing-resource handling.**
5. **Standardize error responses using Problem Details.**
6. **Preserve and strengthen invoice revision idempotency.**
7. **Update the frontend and PDF-service client together with the REST mappings.**
8. **Expand REST contract test coverage before retiring existing endpoints.**

The proposed `/api` prefix, page-size limit of 100, explicit invoice revision PUT mapping and diagnostic endpoint naming are design recommendations. The handling of incomplete PDF data requires confirmation against PDF generation requirements.

This was a static repository-wide source review. No application was started, no tests were executed, and no files were modified. External consumers outside this repository could not be verified.