# SQL folder

The ten schemas are created by `00-create-databases.sql`. Each numbered folder
contains the schema and the seed data copied from that service's
`src/main/resources/db` folder (`*-schema.sql` is H2 compatible,
`*-schema-mysql.sql` is the MySQL variant).

## Do I need to import by hand?

No. Each Spring Boot service runs its own schema and seed script at start-up
(`spring.sql.init`), so the tables and the demo rows appear automatically the
first time the service connects. Manual import is only useful when you want to
inspect or pre-create the empty databases.

## Manual import

1. Create the databases and the application user:

   ```powershell
   mysql -u root -p < sql\00-create-databases.sql
   ```

   Change `CHANGE_ME` in that file, or run
   `ALTER USER 'yard_app'@'%' IDENTIFIED BY '<your password>';`
   and set the same value in `YARD_DB_PASSWORD`.

2. Optional: import one service schema by hand, for example

   ```powershell
   mysql -u yard_app -p yard_container < sql\02-container\container-schema-mysql.sql
   mysql -u yard_app -p yard_container < sql\02-container\container-data.sql
   ```

3. Start the stack with `.\scripts\start-demo.ps1 -Mode Lite` (or `Demo` / `Core`).

The services create their own tables, so importing twice is safe: the scripts
use `CREATE TABLE IF NOT EXISTS` and idempotent seed statements.
