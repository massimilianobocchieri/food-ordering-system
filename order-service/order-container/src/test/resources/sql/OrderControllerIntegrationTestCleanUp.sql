delete from "order".payment_outbox;
delete from "order".orders;
delete from "order".customers where id = 'd215b5f8-0249-4dc5-89a3-51fd148cfb41';
delete from restaurant.order_restaurant_m_view where restaurant_id = 'd215b5f8-0249-4dc5-89a3-51fd148cfb45';