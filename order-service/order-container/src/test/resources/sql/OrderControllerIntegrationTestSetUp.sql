CREATE SCHEMA IF NOT EXISTS restaurant;

CREATE TABLE IF NOT EXISTS restaurant.order_restaurant_m_view
(
    restaurant_id uuid NOT NULL,
    product_id uuid NOT NULL,
    restaurant_name character varying COLLATE pg_catalog."default" NOT NULL,
    restaurant_active boolean NOT NULL,
    product_name character varying COLLATE pg_catalog."default" NOT NULL,
    product_price numeric(10,2) NOT NULL,
    product_available boolean NOT NULL,
    CONSTRAINT order_restaurant_m_view_pkey PRIMARY KEY (restaurant_id, product_id)
);

insert into "order".customers(id, username, first_name, last_name)
values ('d215b5f8-0249-4dc5-89a3-51fd148cfb41', 'user_1', 'First', 'User');

insert into restaurant.order_restaurant_m_view(
    restaurant_id, product_id, restaurant_name, restaurant_active, product_name, product_price, product_available)
values
    ('d215b5f8-0249-4dc5-89a3-51fd148cfb45', 'd215b5f8-0249-4dc5-89a3-51fd148cfb47', 'Test Restaurant', true, 'Pizza Margherita', 50.00, true),
    ('d215b5f8-0249-4dc5-89a3-51fd148cfb45', 'd215b5f8-0249-4dc5-89a3-51fd148cfb48', 'Test Restaurant', true, 'Tiramisu', 25.00, true);