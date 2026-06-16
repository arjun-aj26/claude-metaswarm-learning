-- V2: Shared reference data (read-only lookup tables used by all tenants)
-- ============================================================

-- ============================================================
-- crm_shared.industries
-- ============================================================
CREATE TABLE crm_shared.industries (
    id          SMALLINT    PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    code        VARCHAR(50)  NOT NULL,
    name        VARCHAR(100) NOT NULL,
    parent_id   SMALLINT     REFERENCES crm_shared.industries(id),
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order  SMALLINT     NOT NULL DEFAULT 0,
    CONSTRAINT uq_industries_code UNIQUE (code)
);

INSERT INTO crm_shared.industries (code, name, sort_order) VALUES
    ('TECHNOLOGY',    'Technology',              1),
    ('FINANCE',       'Finance & Banking',       2),
    ('HEALTHCARE',    'Healthcare & Life Sciences', 3),
    ('MANUFACTURING', 'Manufacturing',           4),
    ('RETAIL',        'Retail & E-Commerce',     5),
    ('EDUCATION',     'Education',               6),
    ('REAL_ESTATE',   'Real Estate',             7),
    ('MEDIA',         'Media & Entertainment',   8),
    ('TELECOM',       'Telecommunications',      9),
    ('ENERGY',        'Energy & Utilities',     10),
    ('CONSULTING',    'Consulting & Services',  11),
    ('NONPROFIT',     'Non-Profit',             12),
    ('GOVERNMENT',    'Government',             13),
    ('OTHER',         'Other',                  99);

-- ============================================================
-- crm_shared.countries
-- ============================================================
CREATE TABLE crm_shared.countries (
    id          SMALLINT    PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    iso2        CHAR(2)      NOT NULL,
    iso3        CHAR(3)      NOT NULL,
    name        VARCHAR(100) NOT NULL,
    phone_code  VARCHAR(10),
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_countries_iso2 UNIQUE (iso2),
    CONSTRAINT uq_countries_iso3 UNIQUE (iso3)
);

INSERT INTO crm_shared.countries (iso2, iso3, name, phone_code) VALUES
    ('US', 'USA', 'United States',    '+1'),
    ('GB', 'GBR', 'United Kingdom',   '+44'),
    ('IN', 'IND', 'India',            '+91'),
    ('CA', 'CAN', 'Canada',           '+1'),
    ('AU', 'AUS', 'Australia',        '+61'),
    ('DE', 'DEU', 'Germany',          '+49'),
    ('FR', 'FRA', 'France',           '+33'),
    ('SG', 'SGP', 'Singapore',        '+65'),
    ('AE', 'ARE', 'United Arab Emirates', '+971'),
    ('JP', 'JPN', 'Japan',            '+81');

-- ============================================================
-- crm_shared.currencies
-- ============================================================
CREATE TABLE crm_shared.currencies (
    id          SMALLINT    PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    code        CHAR(3)      NOT NULL,
    name        VARCHAR(50)  NOT NULL,
    symbol      VARCHAR(5),
    decimal_places SMALLINT  NOT NULL DEFAULT 2,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_currencies_code UNIQUE (code)
);

INSERT INTO crm_shared.currencies (code, name, symbol, decimal_places) VALUES
    ('USD', 'US Dollar',          '$',  2),
    ('EUR', 'Euro',               '€',  2),
    ('GBP', 'British Pound',      '£',  2),
    ('INR', 'Indian Rupee',       '₹',  2),
    ('CAD', 'Canadian Dollar',    'C$', 2),
    ('AUD', 'Australian Dollar',  'A$', 2),
    ('SGD', 'Singapore Dollar',   'S$', 2),
    ('AED', 'UAE Dirham',         'د.إ',2),
    ('JPY', 'Japanese Yen',       '¥',  0),
    ('CHF', 'Swiss Franc',        'Fr', 2);

-- ============================================================
-- crm_shared.timezones
-- ============================================================
CREATE TABLE crm_shared.timezones (
    id          SMALLINT    PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    tz_name     VARCHAR(60)  NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    utc_offset  VARCHAR(10)  NOT NULL,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_timezones_tz_name UNIQUE (tz_name)
);

INSERT INTO crm_shared.timezones (tz_name, display_name, utc_offset) VALUES
    ('UTC',                    'UTC',                           'UTC+00:00'),
    ('America/New_York',       'Eastern Time (US & Canada)',    'UTC-05:00'),
    ('America/Chicago',        'Central Time (US & Canada)',    'UTC-06:00'),
    ('America/Denver',         'Mountain Time (US & Canada)',   'UTC-07:00'),
    ('America/Los_Angeles',    'Pacific Time (US & Canada)',    'UTC-08:00'),
    ('America/Toronto',        'Toronto',                       'UTC-05:00'),
    ('Europe/London',          'London',                        'UTC+00:00'),
    ('Europe/Paris',           'Paris',                         'UTC+01:00'),
    ('Europe/Berlin',          'Berlin',                        'UTC+01:00'),
    ('Asia/Kolkata',           'Mumbai',                        'UTC+05:30'),
    ('Asia/Singapore',         'Singapore',                     'UTC+08:00'),
    ('Asia/Tokyo',             'Tokyo',                         'UTC+09:00'),
    ('Asia/Dubai',             'Dubai',                         'UTC+04:00'),
    ('Australia/Sydney',       'Sydney',                        'UTC+10:00');
