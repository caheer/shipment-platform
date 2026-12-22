package com.example.shipment.controller;

import com.example.shipment.model.comment.ShipmentComment;
import com.example.shipment.service.ShipmentCommentService;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;


@RestController
@RequestMapping(path = "/api/shipments/{shipmentId}/comments")
public class ShipmentCommentController {

    private final ShipmentCommentService shipmentCommentService;

    public ShipmentCommentController(ShipmentCommentService shipmentCommentService) {
        this.shipmentCommentService = shipmentCommentService;
    }

    @PostMapping
    public void addNewShipmentComment(@PathVariable UUID shipmentId, @RequestBody ShipmentComment shipmentComment) {
        shipmentCommentService.addNewShipmentComment(shipmentId, shipmentComment);
    }

    @DeleteMapping(path = "/{commentId}")
    public void deleteShipmentComment(@PathVariable UUID shipmentId, @PathVariable UUID commentId) {
        shipmentCommentService.deleteShipmentComment(shipmentId, commentId);

    }
}
