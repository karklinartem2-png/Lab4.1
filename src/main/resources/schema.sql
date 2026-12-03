CREATE TABLE IF NOT EXISTS orders (
    email VARCHAR(255) PRIMARY KEY,
    client_name VARCHAR(255) NOT NULL,
    order_type VARCHAR(50) NOT NULL,
    van_type VARCHAR(50) NOT NULL,
    base_price DOUBLE NOT NULL,
    orders_count INT DEFAULT 1,
    loader VARCHAR(100)
);

CREATE TABLE IF NOT EXISTS order_loaders (
    id INT AUTO_INCREMENT PRIMARY KEY,
    order_email VARCHAR(255) NOT NULL,
    loader_name VARCHAR(255) NOT NULL,
    loader_price DOUBLE NOT NULL,
    FOREIGN KEY (subscription_email) REFERENCES subscriptions(email) ON DELETE CASCADE
);