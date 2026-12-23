-- Keep related history until domain retention policies are agreed.
ALTER TABLE app_user ADD COLUMN withdrawn_at DATETIME(3) NULL;
