# ScaleURL frontend

```powershell
npm install
npm run dev
```

The app opens at `http://localhost:5173`. Copy `.env.example` to `.env.local` only if the API origin should change. Leave `VITE_API_BASE_URL` empty so requests stay on the Vite origin. The dev server proxies `/api` to `http://localhost:8080`, which avoids the missing CORS configuration on the API.

`POST /api/v1/urls` creates a short URL. The returned `shortUrl` opens the redirect in a new tab. Recent links are stored in this browser only. The API has no list endpoint.

Click counts and the URL Analytics page call `GET /api/v1/urls/{shortCode}/analytics`. The total is all-time. Daily, referrer, browser, and device figures come from the same response. System Performance, Infrastructure, and Load Testing read `/api/v1/observability/performance`, `/infrastructure`, and `/experiments`. Load tests are started with k6, not from the page.
