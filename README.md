# DataBase as a Service

DataBase as a Service

## Why

This is an API REST based app ready for you to fork and code.
It is an easy and fast way to create queries as a service for databases, specially the legacy ones. 

## Features

* Java 21 based
* Spring Boot 3.5.16 based
* Swagger ready 
* Simple API
* Simple Unit test
* Simple Home Page
* ready to use
* Postman collection available

## Build and run 

```
$ export MYSQL_ROOT_PASSWORD=... DB_PASSWORD=... DBAAS_ADMIN_PASSWORD=... DBAAS_USER_PASSWORD=...
$ docker compose up -d
$ mvn clean 
$ mvn spring-boot:run
```

| Variable | Use |
|---|---|
| `MYSQL_ROOT_PASSWORD` | MySQL root, only used by the container |
| `DB_PASSWORD` | MySQL user `dbaas`, used by the application (`DB_USER` changes the name) |
| `DBAAS_ADMIN_PASSWORD` | API user `admin`: manages the catalog and runs queries |
| `DBAAS_USER_PASSWORD` | API user `user`: only runs queries |

The application does not start without the last three.

In Postman, set the variables `dbaas_user` and `dbaas_password`.

The `dbaas` MySQL user can only read the `test` database and change the catalog table. The SQL setup runs only when
the `data` folder is empty. On an existing database, create the user and run the two `GRANT` lines of
`sql/mysql-setup.sql` as root. To serve queries on another database, give it `SELECT` there.

Browse http://localhost:8080/

## Shots
 
### Swagger

![Swagger](doc/api2.png)

### Postman

![Postman](doc/postman.png)

## Using

[sql/mysql-setup.sql](sql/mysql-setup.sql) adds four queries to the `sample` service.

```sh
# Show the database version
curl -u "user:$DBAAS_USER_PASSWORD" http://localhost:8080/api/q -H 'Content-Type: application/json' \
  -d '{"service":"sample","method":"catalog","version":"v1"}'

# List schemas
curl -u "user:$DBAAS_USER_PASSWORD" http://localhost:8080/api/q -H 'Content-Type: application/json' \
  -d '{"service":"sample","method":"schemas","version":"v1"}'

# List tables across all visible schemas
curl -u "user:$DBAAS_USER_PASSWORD" http://localhost:8080/api/q -H 'Content-Type: application/json' \
  -d '{"service":"sample","method":"tables","version":"v1"}'

# List tables in the test schema
curl -u "user:$DBAAS_USER_PASSWORD" http://localhost:8080/api/q -H 'Content-Type: application/json' \
  -d '{"service":"sample","method":"tables-by-schema","version":"v1","params":["test"]}'
```

For `tables-by-schema`, replace `test` in the `params` array with the schema name you want to query.

# How to code this project

## Architecture

* Database - MySQL 
* API - Spring Boot

## How it works

When the API is up, there is a table where the system stores dynamic SQLs, which can be called by REST service (all played internally by Spring JDBC Template).

## Suggested tools

* Database - DBeaver 
* API - Spring Tools Suite for Spring Boot

## Before coding

Please take a look at available issues, there are some job that need to be done. 

