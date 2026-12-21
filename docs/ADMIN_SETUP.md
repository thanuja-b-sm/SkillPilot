# SkillPilot v3 — Admin setup

The cleaned baseline does not seed a shared administrator account or hard-coded password.

1. Register a normal account through the application.
2. After the account exists, promote it in the database with a statement like:

```sql
UPDATE users
SET role = 'ADMIN'
WHERE email = 'your-admin-email@example.com';
```

3. Sign in again so the JWT contains the new role.

Use a strong password and never commit it to source control. For production, perform the role change through your controlled deployment/DB administration process.
