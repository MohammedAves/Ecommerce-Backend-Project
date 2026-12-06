# E-Commerce Backend

![Java](https://img.shields.io/badge/Java-17-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.0-green) ![MySQL](https://img.shields.io/badge/MySQL-8.0-blue) ![Razorpay](https://img.shields.io/badge/Razorpay-Test%20Mode-blue)

A REST API backend for an online shopping platform, covering the customer journey from account registration and product discovery to checkout, payment confirmation and order delivery.

The application uses a layered Spring Boot architecture with MySQL persistence, stateless JWT authentication and role-based authorization. Razorpay integration includes a lightweight browser-based checkout page for testing payments.

## 🚀 Features

### Core Functionality

- ✅ **Authentication** — Registration, login, BCrypt password hashing and JWT authentication
- ✅ **Login protection** — Temporary five-minute lockout after three consecutive failed login attempts
- ✅ **Authorization** — Customer and administrator roles, protected endpoints and ownership checks
- ✅ **Product catalogue** — Product management, brand, keyword search, category filtering and inventory tracking
- ✅ **Pricing** — MRP, percentage discounts and automatic selling price calculation
- ✅ **Shopping cart** — Automatic cart creation, quantity management, MRP totals, discounts and payable amount
- ✅ **Delivery addresses** — Saved address creation, retrieval, modification, deletion and ownership validation
- ✅ **Orders** — Order creation with a saved address, purchase history, unpaid cancellation and delivery status updates
- ✅ **Payments** — Razorpay order creation, checkout, signature verification and payment persistence
- ✅ **Data integrity** — Transaction management, database locking during payment confirmation and stock validation
- ✅ **Error handling** — Request validation and centralized exception handling

## 🛠️ Technology Stack

| Component | Technology |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot 3.2.0 |
| Security | Spring Security, JWT (JJWT), BCrypt |
| Persistence | Spring Data JPA, Hibernate, MySQL |
| Payment gateway | Razorpay Java SDK |
| Build | Maven |
| Utilities | Lombok, Jakarta Bean Validation |
| Checkout interface | HTML, CSS, JavaScript |
| API testing | Postman |

## 🔑 Key Features Implementation

### 1. JWT Authentication

- Stateless token-based authentication
- Token expiration: 24 hours
- Password hashing using BCrypt
- Three consecutive failed login attempts trigger a five-minute lockout; subsequent attempts return HTTP 429, even with the correct password
- Successful login resets the failed attempt counter; retries during lockout do not extend its duration
- Login attempt tracking is in memory and resets when the application restarts

### 2. Role-Based Access Control

- Customer role: Standard user operations
- Admin role: Product and order management

### 3. Cart Management

- Automatic cart creation on user registration
- Real-time cart total calculation with discounts
- Duplicate product handling through quantity updates

### 4. Order Processing

- Stock validation before order creation
- Automatic stock deduction after successful payment
- Order status tracking and delivery updates
- Unpaid order cancellation before payment initiation

### 5. Payment Integration

- Razorpay Test Mode integration
- Browser-based checkout using HTML, CSS and JavaScript
- Server-side payment signature and transaction verification
- Payment persistence and automatic order confirmation

### 6. Exception Handling

- Global exception handler
- Request validation and meaningful error messages
- HTTP status codes for handled exceptions

## ⚙️ Getting Started

**Requirements:** JDK 17, Maven 3.6.3+, MySQL 8.0+, a Razorpay test account and Postman (optional).

### 1. Prepare the database

Clone or download this repository, open the project directory, and execute the following in MySQL:

```sql
CREATE DATABASE ecommerce_db;
```

Hibernate creates or updates the application tables at startup. These instructions assume a fresh database; older schemas may require manual migration.

### 2. Configure the application

In `src/main/resources/application.properties`, replace the database placeholders with your local MySQL credentials:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/ecommerce_db
spring.datasource.username=YOUR_DB_USERNAME
spring.datasource.password=YOUR_DB_PASSWORD
```

Set the following environment variables in your terminal or IDE run configuration:

| Variable | Value |
| --- | --- |
| `JWT_SECRET` | A private, randomly generated secret of at least 32 bytes |
| `RAZORPAY_KEY_ID` | Key ID from the Razorpay test dashboard |
| `RAZORPAY_KEY_SECRET` | Corresponding Razorpay test key secret |

For local testing, these values may alternatively be supplied directly in the corresponding properties, but never commit real credentials or signing secrets.

### 3. Start the server

```bash
mvn clean spring-boot:run
```

The server runs at `http://localhost:8080`. The API base URL is `http://localhost:8080/api`.

### 4. Create an administrator manually

There is no separate admin registration endpoint. Every newly registered account receives the `CUSTOMER` role. To create an administrator, first register an account using `POST /api/auth/register`, then execute the following SQL statement in the `ecommerce_db` database:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.com';
```

Replace `admin@example.com` with the email of the account you registered. Log in using that account through `POST /api/auth/login` and use the returned JWT for administrator operations.

## 📚 End-to-End API Walkthrough

Use `http://localhost:8080/api` as the base URL. For JSON requests, select **Body → raw → JSON**.


### 🔐 Authentication Endpoints

#### 1. Register User

**POST** `/auth/register`

**Request Body:**

```json
{
  "email": "customer@example.com",
  "password": "ExamplePassword123",
  "firstName": "John",
  "lastName": "Wick",
  "phone": "9999999999"
}
```

#### 2. Customer Login

**POST** `/auth/login`

**Request Body:**

```json
{
  "email": "customer@example.com",
  "password": "ExamplePassword123"
}
```

Copy the returned `token` and select **Authorization → Bearer Token** in Postman for protected requests. Tokens expire after 24 hours with the default expiration configuration. After three consecutive failed login attempts, further attempts return HTTP 429 (Too Many Requests) until the five-minute lockout expires.

#### 3. Administrator Login

**POST** `/auth/login`

Create an administrator using the Getting Started instructions above, then log in with that account:

**Request Body:**

```json
{
  "email": "admin@example.com",
  "password": "YourAdminPassword"
}
```

Use the actual administrator credentials. Keep the administrator and customer JWTs separate in Postman.

---

### 📦 Product Endpoints

#### 1. Create Product (Admin Only)

**POST** `/products`

**Access:** Admin token required.

**Request Body:**

```json
{
  "name": "OnePlus 13",
  "description": "Smartphone with 256GB storage",
  "brand": "OnePlus",
  "mrp": 80000,
  "discountPercentage": 8,
  "stockQuantity": 10,
  "category": "Electronics"
}
```

The backend calculates `sellingPrice` as MRP minus the percentage discount, rounded to two decimal places. In this example, the selling price is INR 73,600. The discount must be at least zero and less than 100 percent.

#### 2. Get All Products

**GET** `/products`

**Access:** Public.



---

### 🛒 Cart Endpoints

#### 1. Add Product to Cart

**POST** `/cart/items`

**Access:** Customer token required.

**Request Body:**

```json
{
  "productId": 1,
  "quantity": 2
}
```

Substitute the actual product ID. For two units of the example product, an otherwise empty cart returns `totalMrp` of 160000, `totalDiscount` of 12800 and `totalPrice` of 147200.

#### 2. View Shopping Cart

**GET** `/cart`

Use the customer JWT. Verify the products, quantities and totals before proceeding.

---

### 📍 Delivery Address Endpoints

#### 1. Add Delivery Address

**POST** `/addresses`

**Access:** Customer token required.

**Request Body:**

```json
{
  "recipientName": "John Wick",
  "phone": "9999999999",
  "houseNumber": "Flat 302, A Wing",
  "locality": "Andheri West",
  "landmark": "Near Metro Station",
  "city": "Mumbai",
  "state": "Maharashtra",
  "pinCode": "400053",
  "addressType": "HOME"
}
```

Supported address types are `HOME`, `WORK` and `OTHER`. The landmark is optional. Phone numbers and PIN codes must contain 10 and 6 digits respectively.

#### 2. View Saved Addresses

**GET** `/addresses`

Use the customer JWT and copy the selected address ID.

---

### 📋 Order Endpoints

#### 1. Create Order

**POST** `/orders`

**Access:** Customer token required.

**Request Body:**

```json
{
  "addressId": 1
}
```

Substitute the actual saved address ID. The address must belong to the authenticated account, and the cart must contain products.

The order is created with status `PAYMENT_PENDING`. Copy its returned `id` for the following requests. For the example cart, the order total is INR 147,200.

---

### 💳 Payment Integration

#### 1. Initiate Payment

**POST** `/payments/create/{orderId}`

Use the customer JWT and substitute the actual order ID. No request body is required. The backend validates the selected delivery address, refreshes its snapshot and creates a Razorpay order. The response includes `paymentUrl`, `razorpayOrderId`, `amount` (in paise), and payment status `PENDING`.

#### 2. Browser Checkout

The backend integrates Razorpay in Test Mode and provides a lightweight browser-based payment interface built with HTML, CSS and JavaScript. The checkout files are served directly by Spring Boot from `src/main/resources/static/`, without a separate frontend application.

- JWT-authenticated checkout with dynamic order amount and price details.
- Razorpay-hosted payment interface.
- Server-side signature verification and captured payment validation.
- Automatic order confirmation, stock deduction and cart clearance after successful verification.

Open the returned `paymentUrl` in your browser (for example, `http://localhost:8080/payment.html?orderId=1`, using your actual order ID). Paste the customer JWT, click **Load Order**, then **Pay Now** and complete the Razorpay Test Mode checkout.

##### Checkout Interface
<img width="100%" alt="Payment Page" src="https://github.com/user-attachments/assets/637bf5fa-2f66-449c-8041-adb2a211d7f1" />
<img width="100%" alt="Check Out" alt="Screenshot (13)" src="https://github.com/user-attachments/assets/59cfcc93-7889-4739-9b44-b1a40be8a639" />
<img width="100%" alt="Payment Done" alt="Screenshot (17)" src="https://github.com/user-attachments/assets/ac7d827d-72ac-4e1a-b025-0da0658216b5" />


---

### 🚚 Order Fulfillment

#### 1. Verify Order Confirmation

**GET** `/orders/{orderId}`

Use the customer JWT. The order should now have status `ORDER_PLACED`. Check `GET /cart` for an empty cart and `GET /products` for updated stock quantities (8 units remaining for the example product if no other purchases occurred).

#### 2. View All Orders (Admin Only)

**GET** `/orders/admin/all`

Switch to the administrator JWT and locate the newly paid order.

#### 3. Update Order Status (Admin Only)

**PUT** `/orders/admin/{orderId}/status`

Use the administrator JWT and the actual order ID. Send the following JSON bodies in three separate requests to the same endpoint, in order:

**Request Body:**

```json
{
  "status": "PROCESSING"
}
```

```json
{
  "status": "SHIPPED"
}
```

```json
{
  "status": "DELIVERED"
}
```

Each successful request updates the order status.

#### 4. View Order History

**GET** `/orders`

Switch back to the customer JWT. Verify that the order is `DELIVERED`, with its original purchase prices, total amount and shipping address preserved. This completes the registration-to-delivery walkthrough.

Stock is deducted after successful payment confirmation, not when an unpaid order is created. Cancellation before payment initiation therefore does not require stock restoration.

### Delivery address rules

- Users can manage only their own saved addresses, including when authenticated as administrators.
- A valid saved address is required for order creation and payment initiation.
- If the selected address is deleted before payment initiation, payment is rejected. The unpaid order can be cancelled and recreated with another address.
- Address modification, deletion and order cancellation are blocked while a related checkout has a pending or processing payment.
- Completed orders retain their shipping address snapshot even if the saved address is later modified or deleted.

## 📁 Project Structure

```text
src/main/
├── java/com/backend/ecommerce/
│   ├── controller/   REST endpoints
│   ├── dto/          Data transfer objects
│   ├── exception/    Centralized exception handling
│   ├── model/        JPA entities
│   ├── repository/   Database access
│   ├── security/     Security configuration and authentication
│   ├── service/      Business logic
│   └── EcommerceBackendApplication.java
└── resources/
    ├── static/       Payment checkout page, CSS and JavaScript
    └── application.properties
```

The database contains eight tables: `users`, `products`, `carts`, `cart_items`, `addresses`, `orders`, `order_items` and `payments`.

## 🧪 Testing and Scope

The core customer, administrator and payment workflows have been tested manually using Postman and Razorpay Test Mode. Testing covers authentication, temporary login lockout and recovery, role-based authorization, product management, discount calculations, shopping cart operations, delivery address management, payment verification, stock deduction, cart clearance and the complete order lifecycle.

The application is intended for development and testing purposes, demonstrating an end-to-end e-commerce backend with secure authentication, structured business logic, database persistence and integrated payment processing.
