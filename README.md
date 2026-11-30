# food-ordering-system

### TODO
- Add more UT mainly for domain application service missing to document and enforce domain logic invariants
- Handle Outbox stuff in the correct layer (i.e the scheduler and the implementation) coz at the moment application service is depending on infrastructure module and that smells
- Add observability in the project (distributed tracing, logging, metrics)
- Enforce idempotency with a concept of eventId saved in the outbox table of the emitting service, creating an inbox/processed event table of the receiving service and using it for idepmpotency check in the event listener called by kafka consumer adapter
- Implement consistency with outbox pattern in Customer Service

