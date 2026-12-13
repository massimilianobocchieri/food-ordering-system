@integration
Feature: Restaurant Approval SAGA State Transitions
  As the order orchestrator
  I want to process restaurant approval and rejection responses idempotently
  So that orders transition reliably to APPROVED or initiate compensation on rejection

  Scenario: Restaurant approves a paid order and transitions it to APPROVED
    Given a paid order awaiting restaurant approval in the database
    When the restaurant sends an "APPROVED" response for the order
    Then the order status becomes "APPROVED"
    And both approval and payment outbox records are marked "SUCCEEDED"

  Scenario: Duplicate restaurant approval is handled idempotently
    Given a paid order awaiting restaurant approval in the database
    When the restaurant sends an "APPROVED" response twice for the same order
    Then the order remains in status "APPROVED" without duplicate side effects

  Scenario: Restaurant rejects an order and triggers SAGA compensation
    Given a paid order awaiting restaurant approval in the database
    When the restaurant sends a "REJECTED" response with reasons:
      | Product out of stock |
      | Kitchen closed       |
    Then the order status transitions to "CANCELLING" with failure reason "Product out of stock"
    And a compensating payment outbox message is created in status "STARTED"