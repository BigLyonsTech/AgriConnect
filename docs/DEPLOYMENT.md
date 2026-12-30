# Deploying AgriConnect

Backend and PostgreSQL run on Render (`render.yaml`), the frontend on Vercel (`frontend/vercel.json`).

## 1. Backend on Render

1. Sign in at https://dashboard.render.com with GitHub.
2. Choose **New > Blueprint** and pick this repository. Render reads `render.yaml`.
3. Fill in the values it asks for:

   | Setting | Value |
   |---|---|
   | `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` for now; the Vercel address in step 3 |
   | `PLATFORM_ADMIN_EMAIL` | An address without an AgriConnect account |
   | `PLATFORM_ADMIN_PASSWORD` | A new password of 12 or more characters |
   | `PAYSTACK_SECRET_KEY` | The **test** key (`sk_test_...`) |
   | `WEATHER_API_KEY` | The OpenWeatherMap key |

   Render creates `JWT_SECRET` and the database login itself.
4. When the deploy is live, open `https://<your-service>.onrender.com/actuator/health`. It should show `"status":"UP"`.

## 2. Frontend on Vercel

1. Sign in at https://vercel.com with GitHub, choose **Add New > Project** and import this repository.
2. Set **Root Directory** to `frontend`.
3. Add the environment variable `VITE_API_BASE_URL` with the Render address, without a slash at the end.
4. Deploy. `VITE_API_BASE_URL` is built into the page, so redeploy after changing it.

## 3. Connect them

1. On Render, set `CORS_ALLOWED_ORIGINS` to the main Vercel address, such as `https://agriconnect.vercel.app`: no slash at the end. Preview addresses are refused unless you add them, separated by commas.
2. In the Paystack dashboard, in test mode, set the webhook URL to `https://<your-service>.onrender.com/api/payments/webhook`.

## Limits of Render's free plan

- The backend sleeps after 15 minutes without visitors, and starting it can take over a minute. The website wakes it as soon as a page opens and shows "Waking up the farm" to anyone who has to wait. Before a presentation, open the health address first and wait for `UP`.
- Automatic release and refunds do not run while it sleeps. They continue once it is awake.
- **The free database expires 30 days after it is created, has no backups, and is deleted 14 days later unless upgraded.** Use it for testing only.
- The login limit (10 attempts a minute) counts by IP address. Behind Render's proxy, visitors may share one count.
