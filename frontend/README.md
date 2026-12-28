# TutorFlow Frontend

The React and Vite client for TutorFlow. The application is organized by feature under `src/features/`, with application setup in `src/app/` and reusable code in `src/shared/`.

## Development

Run the following commands from this directory to install dependencies and start the development server.

```bash
npm ci
npm run dev
```

The backend API address is configured in `src/shared/config/api.js`. See the [project README](../README.md) for full setup instructions.

## Checks

```bash
npm run lint
npm run build
npm test
```