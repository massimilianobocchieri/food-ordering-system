insert into "order".orders(id, customer_id, restaurant_id, tracking_id, price, order_status, failure_messages)
values('d215b5f8-0249-4dc5-89a3-51fd148cfb17', 'd215b5f8-0249-4dc5-89a3-51fd148cfb41', 'd215b5f8-0249-4dc5-89a3-51fd148cfb45',
 'd215b5f8-0249-4dc5-89a3-51fd148cfb18', 100.00, 'PAID', '');

insert into "order".order_items(id, order_id, product_id, price, quantity, sub_total)
values(1, 'd215b5f8-0249-4dc5-89a3-51fd148cfb17', 'd215b5f8-0249-4dc5-89a3-51fd148cfb47', 100.00, 1, 100.00);

insert into "order".order_address(id, order_id, street, postal_code, city)
values('d215b5f8-0249-4dc5-89a3-51fd148cfb15', 'd215b5f8-0249-4dc5-89a3-51fd148cfb17', 'test street', '1000AA', 'test city');

insert into "order".payment_outbox(id, saga_id, created_at, type, payload, outbox_status, saga_status, order_status, version)
values ('8904808e-286f-449b-9b56-b63ba8351cf2', '15a497c1-0f4b-4eff-b9f4-c402c8c07afa', current_timestamp, 'OrderProcessingSaga',
 '{"price": 100.00, "order_id": "d215b5f8-0249-4dc5-89a3-51fd148cfb17", "created_at": "2026-12-12T10:30:00Z",
  "customer_id": "d215b5f8-0249-4dc5-89a3-51fd148cfb41", "payment_order_status": "PENDING"}',
 'COMPLETED', 'PROCESSING', 'PAID', 0);

insert into "order".restaurant_approval_outbox(id, saga_id, created_at, type, payload, outbox_status, saga_status, order_status, version)
values ('4d4b9f32-7c91-4d7c-9c31-9a2e9a456011', '15a497c1-0f4b-4eff-b9f4-c402c8c07afa', current_timestamp, 'OrderProcessingSaga',
 '{"order_id": "d215b5f8-0249-4dc5-89a3-51fd148cfb17", "restaurant_id": "d215b5f8-0249-4dc5-89a3-51fd148cfb45",
  "price": 100.00, "created_at": "2026-12-12T10:30:00Z", "restaurant_order_status": "PAID",
  "products": [{"id": "d215b5f8-0249-4dc5-89a3-51fd148cfb47", "quantity": 1}]}',
 'COMPLETED', 'PROCESSING', 'PAID', 0);