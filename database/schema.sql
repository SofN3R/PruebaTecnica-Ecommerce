CREATE DATABASE IF NOT EXISTS ecommerce_tgs
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE ecommerce_tgs;

CREATE TABLE IF NOT EXISTS category (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description TEXT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (code)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS product (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    name VARCHAR(180) NOT NULL,
    id_category BIGINT UNSIGNED NOT NULL,
    brand VARCHAR(120) NULL,
    description TEXT NULL,
    price DECIMAL(12,2) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_product_category (id_category),
    CONSTRAINT fk_product_category
        FOREIGN KEY (id_category) REFERENCES category (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_product_price CHECK (price >= 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS variant (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_product BIGINT UNSIGNED NOT NULL,
    sku VARCHAR(80) NOT NULL,
    variant_type VARCHAR(80) NULL,
    color VARCHAR(80) NULL,
    size VARCHAR(50) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_variant_sku (sku),
    KEY idx_variant_product (id_product),
    CONSTRAINT fk_variant_product
        FOREIGN KEY (id_product) REFERENCES product (id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS inventory (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_variant BIGINT UNSIGNED NOT NULL,
    stock INT UNSIGNED NOT NULL DEFAULT 0,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_inventory_variant (id_variant),
    CONSTRAINT fk_inventory_variant
        FOREIGN KEY (id_variant) REFERENCES variant (id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    number_identification VARCHAR(40) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    phone_number VARCHAR(30) NULL,
    email VARCHAR(190) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    role VARCHAR(30) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_identification (number_identification),
    UNIQUE KEY uk_users_email (email)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS customer (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_user BIGINT UNSIGNED NOT NULL,
    city VARCHAR(120) NULL,
    address VARCHAR(255) NULL,
    frequent_customer BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id),
    UNIQUE KEY uk_customer_user (id_user),
    CONSTRAINT fk_customer_user
        FOREIGN KEY (id_user) REFERENCES users (id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS employee (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_user BIGINT UNSIGNED NOT NULL,
    position VARCHAR(120) NOT NULL,
    permissions VARCHAR(1000) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_user (id_user),
    CONSTRAINT fk_employee_user
        FOREIGN KEY (id_user) REFERENCES users (id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS orders (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    order_number VARCHAR(50) NOT NULL,
    create_date DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    subtotal DECIMAL(12,2) NOT NULL,
    total DECIMAL(12,2) NOT NULL,
    final_amount DECIMAL(12,2) NOT NULL,
    shipping_cost DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    random_order BOOLEAN NOT NULL DEFAULT FALSE,
    id_user BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_orders_number (order_number),
    KEY idx_orders_user_date_status (id_user, create_date, status),
    CONSTRAINT fk_orders_user
        FOREIGN KEY (id_user) REFERENCES users (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_orders_amounts CHECK (
        subtotal >= 0 AND total >= 0 AND final_amount >= 0 AND shipping_cost >= 0
    )
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS order_item (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_order BIGINT UNSIGNED NOT NULL,
    id_variant BIGINT UNSIGNED NOT NULL,
    quantity INT UNSIGNED NOT NULL,
    unit_price_at_purchase DECIMAL(12,2) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_item_variant (id_order, id_variant),
    KEY idx_order_item_variant (id_variant),
    CONSTRAINT fk_order_item_order
        FOREIGN KEY (id_order) REFERENCES orders (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_order_item_variant
        FOREIGN KEY (id_variant) REFERENCES variant (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_order_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_order_item_price CHECK (unit_price_at_purchase >= 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS order_discount (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_order BIGINT UNSIGNED NOT NULL,
    discount_type VARCHAR(30) NOT NULL,
    discount_percentage DECIMAL(5,2) NOT NULL,
    discount_amount DECIMAL(12,2) NOT NULL,
    random_order_discount BOOLEAN NOT NULL DEFAULT FALSE,
    additional_discount BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_discount_order (id_order),
    CONSTRAINT fk_order_discount_order
        FOREIGN KEY (id_order) REFERENCES orders (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_discount_percentage CHECK (
        discount_percentage >= 0 AND discount_percentage <= 100
    ),
    CONSTRAINT chk_discount_amount CHECK (discount_amount >= 0),
    CONSTRAINT chk_discount_type CHECK (
        discount_type IN ('TIME_WINDOW', 'RANDOM_ORDER', 'FREQUENT_CUSTOMER')
    )
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_user BIGINT UNSIGNED NULL,
    action VARCHAR(100) NOT NULL,
    entity_name VARCHAR(100) NOT NULL,
    entity_id BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    details JSON NULL,
    PRIMARY KEY (id),
    KEY idx_audit_logs_entity (entity_name, entity_id),
    KEY idx_audit_logs_user_date (id_user, created_at),
    CONSTRAINT fk_audit_logs_user
        FOREIGN KEY (id_user) REFERENCES users (id)
        ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB;
