ALTER TABLE mibt_result
    ADD COLUMN nearby_types VARCHAR(47) NOT NULL DEFAULT '' AFTER tied_types;
