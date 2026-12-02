# Demo seed data — DEVELOPMENT ONLY

> **Never run these files against a shared or production database.**
> Flyway owns `chatsphere`; seed data is not a migration and is never applied on boot.

Placeholders only: add `.sql` files here for local demos, then apply them explicitly
with `psql` to the **local** database after Flyway has migrated:

```powershell
Get-Content backend\src\main\resources\db\seed\demo.sql |
  docker compose exec -T postgres psql -U chatsphere -d chatsphere -v ON_ERROR_STOP=1 -f -
```

Use throwaway emails/usernames (for example `demo+1@example.test`) and remember to
remove the rows (or reset the volume) before capturing screenshots that look like real data.
