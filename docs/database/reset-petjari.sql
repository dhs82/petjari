-- LOCAL DEVELOPMENT ONLY: deletes all application and batch data in `petjari`.
-- It intentionally preserves Flyway schema history and table definitions.
-- Back up anything needed before running. Never use on shared or production DBs.

DELIMITER //
CREATE PROCEDURE assert_petjari_database()
BEGIN
    IF DATABASE() IS NULL OR DATABASE() <> 'petjari' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Refusing reset: select the petjari database explicitly.';
    END IF;
END //
DELIMITER ;

CALL assert_petjari_database();
DROP PROCEDURE assert_petjari_database;

SET FOREIGN_KEY_CHECKS = 0;

TRUNCATE TABLE chat_messages;
TRUNCATE TABLE chat_rooms;
TRUNCATE TABLE property_offers;
TRUNCATE TABLE notifications;
TRUNCATE TABLE reports;
TRUNCATE TABLE reviews;
TRUNCATE TABLE property_view_histories;
TRUNCATE TABLE property_favorites;
TRUNCATE TABLE property_options;
TRUNCATE TABLE property_images;
TRUNCATE TABLE property_pet_fit_scores;
TRUNCATE TABLE property_pet_policies;
TRUNCATE TABLE properties;
TRUNCATE TABLE user_pet_fit_weights;
TRUNCATE TABLE user_pet_profiles;
TRUNCATE TABLE social_accounts;
TRUNCATE TABLE agent_profiles;
TRUNCATE TABLE admin_audit_logs;
TRUNCATE TABLE notices;
TRUNCATE TABLE users;

TRUNCATE TABLE commercial_stores;
TRUNCATE TABLE region_population;
TRUNCATE TABLE transaction_deals;
TRUNCATE TABLE facilities;
TRUNCATE TABLE buildings;
TRUNCATE TABLE staging_external_records;
TRUNCATE TABLE sync_dead_letters;
TRUNCATE TABLE sync_jobs;
TRUNCATE TABLE regions;

TRUNCATE TABLE BATCH_STEP_EXECUTION_CONTEXT;
TRUNCATE TABLE BATCH_JOB_EXECUTION_CONTEXT;
TRUNCATE TABLE BATCH_STEP_EXECUTION;
TRUNCATE TABLE BATCH_JOB_EXECUTION_PARAMS;
TRUNCATE TABLE BATCH_JOB_EXECUTION;
TRUNCATE TABLE BATCH_JOB_INSTANCE;
TRUNCATE TABLE BATCH_STEP_EXECUTION_SEQ;
TRUNCATE TABLE BATCH_JOB_EXECUTION_SEQ;
TRUNCATE TABLE BATCH_JOB_SEQ;

INSERT INTO BATCH_STEP_EXECUTION_SEQ (ID, UNIQUE_KEY) VALUES (0, '0');
INSERT INTO BATCH_JOB_EXECUTION_SEQ (ID, UNIQUE_KEY) VALUES (0, '0');
INSERT INTO BATCH_JOB_SEQ (ID, UNIQUE_KEY) VALUES (0, '0');

SET FOREIGN_KEY_CHECKS = 1;

SELECT 'petjari local data reset complete; Flyway history preserved' AS result;
