#!/bin/bash

echo "Delete debezium connectors"

curl --location --request DELETE 'localhost:8083/connectors/order-payment-connector'
curl --location --request DELETE 'localhost:8083/connectors/order-restaurant-connector'
curl --location --request DELETE 'localhost:8083/connectors/payment-order-connector'
curl --location --request DELETE 'localhost:8083/connectors/restaurant-order-connector'

echo "Shutdown kafka cluster"

docker-compose -f common.yml -f kafka_cluster.yml down

sleep 5

echo "Shutdown init postgres"

docker-compose -f common.yml -f postgres_debezium.yml down -v

sleep 5

echo "Deleting Kafka volumes"

yes | rm -r ./volumes/kafka/*

echo "Deleting Postgres volumes"

yes | rm -r ./volumes/postgres/*

echo "Shutdown services"