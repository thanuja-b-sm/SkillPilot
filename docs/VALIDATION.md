# SkillPilot v3 validation notes

> Historical static-validation record from an earlier cleaned copy. Its statement that dependency-backed builds were unavailable is not current evidence. Current test results are in [Phase 0 Discovery Report](audit/PHASE_0_DISCOVERY_REPORT.md).

Static validation completed in the cleaned working copy:

- All frontend `.ts` / `.tsx` files transpile successfully with TypeScript syntax diagnostics enabled.
- Relative frontend imports were checked for missing local modules.
- `frontend/server.ts` transpiles successfully.
- Obsolete frontend intelligence files and deleted backend classes have no active source references.

Full dependency-backed builds were not completed inside the isolated environment because the project dependencies were not available locally and package/Maven downloads were unavailable. Run the commands below on a development machine with network access:

```powershell
cd frontend
npm ci
npm run lint
npm run build

cd ..\backend
.\mvnw.cmd test
.\mvnw.cmd package
```

Before running the application, configure MySQL and the environment variables described in `backend/.env.example`.
