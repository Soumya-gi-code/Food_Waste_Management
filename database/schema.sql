-- =====================================================================
--  Smart Food Waste Management & Donation System  -  MySQL 8 schema
--  LNCT x HCL Mini Hackathon 2026, Problem Statement 4
--
--  The Spring Boot app creates/updates these tables automatically
--  (spring.jpa.hibernate.ddl-auto=update). This script is provided as the
--  required "MySQL schema / SQL script" and can be run by hand instead:
--      mysql -u root -p < database/schema.sql
-- =====================================================================
CREATE DATABASE IF NOT EXISTS food_donation_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE food_donation_db;

CREATE TABLE IF NOT EXISTS donors (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(120) NOT NULL,
    donor_type  VARCHAR(20)  NOT NULL,            -- RESTAURANT | HOSTEL | HOTEL | EVENT_ORGANIZER | OTHER
    email       VARCHAR(150) NOT NULL,
    phone       VARCHAR(15)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,          -- BCrypt hash, never the real password
    address     VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_donor_email (email)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS ngos (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    name                VARCHAR(150) NOT NULL,
    registration_number VARCHAR(50)  NOT NULL,
    email               VARCHAR(150) NOT NULL,
    phone               VARCHAR(15)  NOT NULL,
    password_hash       VARCHAR(100) NOT NULL,   -- BCrypt hash, never the real password
    address             VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ngo_email (email),
    UNIQUE KEY uk_ngo_registration (registration_number)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS donations (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    donor_id        BIGINT       NOT NULL,
    food_type       VARCHAR(100) NOT NULL,
    description     VARCHAR(500) NULL,
    quantity        INT          NOT NULL,         -- number of servings
    pickup_location VARCHAR(255) NOT NULL,
    expiry_time     DATETIME(6)  NOT NULL,
    status          VARCHAR(15)  NOT NULL DEFAULT 'AVAILABLE',   -- AVAILABLE | REQUESTED | ACCEPTED | COLLECTED
    accepted_ngo_id BIGINT       NULL,
    created_at      DATETIME(6)  NOT NULL,
    collected_at    DATETIME(6)  NULL,
    PRIMARY KEY (id),
    KEY idx_donation_status (status),
    CONSTRAINT fk_donation_donor FOREIGN KEY (donor_id)        REFERENCES donors (id),
    CONSTRAINT fk_donation_ngo   FOREIGN KEY (accepted_ngo_id) REFERENCES ngos (id),
    CONSTRAINT chk_donation_qty  CHECK (quantity > 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS collection_requests (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    donation_id  BIGINT       NOT NULL,
    ngo_id       BIGINT       NOT NULL,
    status       VARCHAR(15)  NOT NULL DEFAULT 'PENDING',        -- PENDING | ACCEPTED | REJECTED
    message      VARCHAR(300) NULL,
    requested_at DATETIME(6)  NOT NULL,
    responded_at DATETIME(6)  NULL,
    PRIMARY KEY (id),
    KEY idx_request_donation (donation_id),
    KEY idx_request_ngo (ngo_id),
    CONSTRAINT fk_request_donation FOREIGN KEY (donation_id) REFERENCES donations (id),
    CONSTRAINT fk_request_ngo      FOREIGN KEY (ngo_id)      REFERENCES ngos (id)
) ENGINE=InnoDB;
