-- =====================================================================
--  Queries to run live during the demo to PROVE that real database
--  operations happen (run them in MySQL Workbench / mysql CLI).
--  Register a donor and an NGO in the app first, then post / request / accept food so there are rows to show.
-- =====================================================================
USE food_donation_db;

-- 1. Passwords are stored as BCrypt hashes ($2a$10$...), not as text
SELECT id, name, email, LEFT(password_hash, 20) AS password_hash_start FROM donors;

-- 2. Every donation with its donor and (if any) the NGO that got it
SELECT d.id, d.food_type, d.quantity, d.status, d.expiry_time,
       dn.name AS donor, n.name AS accepted_ngo
FROM donations d
JOIN donors dn      ON dn.id = d.donor_id
LEFT JOIN ngos n    ON n.id  = d.accepted_ngo_id
ORDER BY d.created_at DESC;

-- 3. Who asked for what, and what the donor answered
SELECT r.id, d.food_type, n.name AS ngo, r.status, r.message, r.requested_at, r.responded_at
FROM collection_requests r
JOIN donations d ON d.id = r.donation_id
JOIN ngos n      ON n.id = r.ngo_id
ORDER BY r.requested_at DESC;

-- 4. The numbers shown on the Impact page
SELECT COUNT(*)                                             AS total_donations,
       COALESCE(SUM(quantity), 0)                           AS total_servings,
       COALESCE(SUM(CASE WHEN status = 'COLLECTED' THEN quantity END), 0) AS collected_servings
FROM donations;

-- 5. Donations per status (the coloured bar on the Impact page)
SELECT status, COUNT(*) AS donations, SUM(quantity) AS servings FROM donations GROUP BY status;

-- 6. Leaderboard of donors (top donors by food really collected)
SELECT dn.name, SUM(d.quantity) AS servings, COUNT(*) AS donations
FROM donations d JOIN donors dn ON dn.id = d.donor_id
WHERE d.status = 'COLLECTED'
GROUP BY dn.id, dn.name ORDER BY servings DESC LIMIT 5;
