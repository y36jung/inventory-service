-- The service logs in as user_app. Admin owns the tables, so user_app can't change its own permissions.
CREATE ROLE user_app LOGIN PASSWORD '${user_app_password}';

GRANT SELECT, INSERT, UPDATE ON products, stock TO user_app;

-- History is add-only: no UPDATE or DELETE.
GRANT SELECT, INSERT ON stock_history TO user_app;
