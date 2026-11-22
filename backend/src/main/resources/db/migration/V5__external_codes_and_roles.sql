CREATE TABLE account_roles (
    code user_role PRIMARY KEY,
    display_name VARCHAR(100) NOT NULL
);
INSERT INTO account_roles VALUES
    ('CLIENT', 'Клиент'), ('EXECUTOR', 'Исполнитель'), ('ADMIN', 'Администратор');
ALTER TABLE users ADD CONSTRAINT fk_users_role FOREIGN KEY (role) REFERENCES account_roles(code);
UPDATE requests SET external_code = 'REQ-' || request_number WHERE external_code IS NULL;
CREATE FUNCTION set_request_external_code() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.external_code IS NULL THEN
        NEW.external_code := 'REQ-' || NEW.request_number;
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER request_external_code BEFORE INSERT ON requests
FOR EACH ROW EXECUTE FUNCTION set_request_external_code();
ALTER TABLE requests ALTER COLUMN external_code SET NOT NULL;
