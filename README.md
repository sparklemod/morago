# Morago
A service for calling translators on various topics in real time

### Features

- Build profiles: local, prod
- File storage support: Local, S3
- Balance management services: Deposit and Withdrawal
- Role-based access control: Admin, Translator, User
- Dedicated endpoints and services per role
- Real-time communication via WebSocket API (calls & notifications)

## Prerequisites

Docker and Docker Compose

Maven
## Quick Start

- Copy `.env.example` to `.env` and fill in the empty values

- Start the Database

```
docker-compose up -d --build
```

- Start the Application

```
mvn clean install -DskipTests spring-boot:run
```

With the `local` profile, test data from [data.sql](/src/main/resources/data.sql) is loaded on startup

## API
http://localhost:8080/swagger-ui/index.html#/
