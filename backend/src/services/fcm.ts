import { importPKCS8, SignJWT } from "jose";
import type { Env } from "../types";

interface FirebaseServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

export interface PushNotificationPayload {
  fcmToken: string;
  title: string;
  body: string;
  data?: Record<string, string>;
}

/**
 * Edge-native Firebase Cloud Messaging (FCM HTTP v1) sender using Web Crypto (`jose`).
 * Requires `FIREBASE_SERVICE_ACCOUNT_JSON` secret in Cloudflare Workers (`wrangler secret put`).
 * Gracefully no-ops in local dev if not configured so API workflows never crash.
 */
export async function sendFcmPush(
  env: Env,
  payload: PushNotificationPayload,
): Promise<{ sent: boolean; reason?: string }> {
  if (!env.FIREBASE_SERVICE_ACCOUNT_JSON) {
    console.info("[FCM] Skipped push (FIREBASE_SERVICE_ACCOUNT_JSON not configured):", payload.title);
    return { sent: false, reason: "FCM_NOT_CONFIGURED" };
  }

  let sa: FirebaseServiceAccount;
  try {
    sa = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT_JSON) as FirebaseServiceAccount;
  } catch {
    console.error("[FCM] Invalid FIREBASE_SERVICE_ACCOUNT_JSON format");
    return { sent: false, reason: "INVALID_SERVICE_ACCOUNT" };
  }

  // 1. Create a short-lived Google OAuth2 assertion JWT signed with RS256
  const privateKey = await importPKCS8(sa.private_key, "RS256");
  const assertionJwt = await new SignJWT({
    scope: "https://www.googleapis.com/auth/firebase.messaging",
  })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(sa.client_email)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt()
    .setExpirationTime("55m")
    .sign(privateKey);

  // 2. Exchange assertion JWT for a Google OAuth2 access token
  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: assertionJwt,
    }),
  });

  if (!tokenRes.ok) {
    console.error("[FCM] Failed to acquire OAuth2 token:", tokenRes.status);
    return { sent: false, reason: "OAUTH_FAILED" };
  }

  const { access_token } = (await tokenRes.json()) as { access_token: string };

  // 3. Send push notification via FCM HTTP v1 API
  const fcmUrl = `https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`;
  const pushRes = await fetch(fcmUrl, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${access_token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      message: {
        token: payload.fcmToken,
        notification: {
          title: payload.title,
          body: payload.body,
        },
        data: payload.data ?? {},
      },
    }),
  });

  if (!pushRes.ok) {
    console.error("[FCM] Push send failed:", pushRes.status, await pushRes.text());
    return { sent: false, reason: `FCM_HTTP_${pushRes.status}` };
  }

  return { sent: true };
}
