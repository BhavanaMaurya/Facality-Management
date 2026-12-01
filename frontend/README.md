# EduSphere — Frontend

Angular 21 + Tailwind CSS 4. See the root [README](../README.md) and [REQUIREMENTS.md](../REQUIREMENTS.md).

```bash
npm install --legacy-peer-deps
npm start            # http://localhost:4200, API at http://localhost:8080/api
npm run build        # production build (API at /api)
```

- Theme tokens and shared classes (`.card`, `.btn-primary`, `.form-input`, ...): `src/tailwind.css`
- API URL: `src/environments/environment*.ts`

```
src/app/
  core/        models, services (auth, user, department, toast, confirm), guards, interceptors, utils
  shared/      layout (sidebar + header), modal, confirm dialog, toast
  features/    auth (login, change-password), dashboard, users, departments
```
