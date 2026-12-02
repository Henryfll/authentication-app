-- Cómo recibe el cliente el refresh token: cookie HttpOnly (solo mismo sitio) o body (cualquier dominio).
ALTER TABLE application_clients
    ADD COLUMN refresh_delivery VARCHAR(10);

UPDATE application_clients
SET refresh_delivery = CASE WHEN platform = 'WEB' THEN 'COOKIE' ELSE 'BODY' END;

ALTER TABLE application_clients
    ALTER COLUMN refresh_delivery SET NOT NULL;

ALTER TABLE application_clients
    ADD CONSTRAINT ck_application_clients_refresh_delivery
        CHECK (refresh_delivery IN ('COOKIE', 'BODY')),
    ADD CONSTRAINT ck_application_clients_cookie_web
        CHECK (refresh_delivery = 'BODY' OR platform = 'WEB');
