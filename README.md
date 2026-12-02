# helpradar

HelpRadar is a web-based mutual aid platform with a responsive interface for desktop and mobile. 
It combines structured announcements, an interactive map with radius search, real-time chat, reviews, and moderation in one product.

## Stripe donations

An active gathering can accept one-time card donations in UAH through Stripe Checkout. The charge goes to the author's connected Stripe account. Gathering progress combines the manually reported jar balance with gross confirmed card donations. Authors continue to edit only the jar balance.

1. Enable Stripe Connect for the platform and onboard the gathering author. Verify that their connected account can accept UAH card payments. [Managing connected accounts](https://docs.stripe.com/connect/dashboard/managing-individual-accounts) · [Direct charges](https://docs.stripe.com/connect/direct-charges)
2. Set these variables in the backend environment or `backend/.env`. Replace the example user ID and account ID with the author's HelpRadar user ID and corresponding connected account. Authors without a mapping can still collect donations via monobank.

   ```dotenv
   APP_URL=http://localhost:5173
   STRIPE_SECRET_KEY=sk_test_...
   STRIPE_WEBHOOK_SECRET=whsec_...
   STRIPE_CONNECTED_ACCOUNTS='{"42":"acct_example"}'
   ```

3. Register a **connected accounts** webhook at `https://<backend-host>/api/payments/stripe/webhook` for `checkout.session.completed`, `checkout.session.async_payment_succeeded`, `checkout.session.async_payment_failed`, and `checkout.session.expired`. Use its signing secret above. For local testing, run `stripe listen --forward-connect-to localhost:8080/api/payments/stripe/webhook` and use the signing secret printed by the CLI. [Connect webhooks](https://docs.stripe.com/connect/webhooks)
4. Apply the backend migrations with `npm run migration:run` if startup migrations are disabled. Restart the backend and open an active gathering owned by the mapped user. In Stripe test mode, choose **Donate with Stripe** and complete Checkout with a [Stripe test card](https://docs.stripe.com/testing). The gathering confirms the donation after the signed webhook arrives.
