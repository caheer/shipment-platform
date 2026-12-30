# Shipment Platform

A personal Java backend project developed to explore and practise
different approaches to application architecture, microservices
and distributed systems.

The application provides a simplified shipment management system,
including customer management, shipment tracking, invoice generation
and PDF document generation.

## Technology stack

- Java, Spring Boot, Maven
- Spring Data JPA, Hibernate, PostgreSQL
- REST APIs
- Apache Kafka
- Docker and Docker Compose
- AWS S3
- Apache PDFBox

## Services

- shipment-service – shipment and customer management
- invoice-service – invoice generation and pricing
- pdf-service – asynchronous PDF generation and storage
- notification-service – notification handling (in development)
- reports-service – reporting (experimental)

## Areas of interest

- Service-to-service communication
- Synchronous and asynchronous processing
- REST API design and error handling
- Messaging and event-driven architecture
- Transaction management and data consistency
- Database performance and query optimisation
- Containerisation and cloud integration

## Project status

This is an ongoing learning and experimentation project.
The implementation evolves as I explore different technical
approaches and revisit earlier design decisions.

Some functionality is intentionally simplified or incomplete.
The frontend serves primarily as a lightweight testing interface
for backend functionality.
