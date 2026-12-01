\getenv db POSTGRES_DB
\getenv migrator_password IDENTITY_MIGRATOR_PASSWORD
\getenv app_password IDENTITY_APP_PASSWORD

CREATE ROLE identity_migrator LOGIN PASSWORD :'migrator_password';
CREATE ROLE identity_app LOGIN PASSWORD :'app_password';

REVOKE CONNECT ON DATABASE :"db" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"db" TO identity_migrator, identity_app;

CREATE SCHEMA identity AUTHORIZATION identity_migrator;
GRANT USAGE ON SCHEMA identity TO identity_app;

ALTER ROLE identity_migrator IN DATABASE :"db" SET search_path TO identity;
ALTER ROLE identity_app IN DATABASE :"db" SET search_path TO identity;

ALTER DEFAULT PRIVILEGES FOR ROLE identity_migrator IN SCHEMA identity
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO identity_app;
