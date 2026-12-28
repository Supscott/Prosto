// Asks Google Play whether a request comes from Prosto as Play installed it (Play Integrity, standard requests).
import { sha256 } from "./request.ts";

const PACKAGE = "com.jestk.browser";
const OAUTH = "https://oauth2.googleapis.com/token";
const SCOPE = "https://www.googleapis.com/auth/playintegrity";
/** The app asks for a token right before it sends the request. */
const MAX_AGE_MS = 10 * 60_000;
const TIMEOUT_MS = 10_000;

/** "refused" is the app's fault; "unavailable" means that Google did not answer. */
export type AppVerdict = "ok" | "refused" | "unavailable";

/** The HTTP status and the error of each way a request is not let in. */
export const APP_REFUSALS = { refused: [412, "app"], unavailable: [503, "app_check"] } as const;

export interface AppCheckConfig {
  /** The service account's key file as Google gives it; null when it is not set. */
  serviceAccount: string | null;
  /** Lets every app in, but still asks Google and logs the answer. */
  allowUnverified: boolean;
  /** Hashed device ids, as stored in builder_devices, that need no answer from Google. */
  trustedDevices: string[];
}

export interface Payload {
  requestDetails?: { requestPackageName?: string; requestHash?: string; timestampMillis?: string };
  appIntegrity?: { appRecognitionVerdict?: string; versionCode?: string };
  accountDetails?: { appLicensingVerdict?: string };
  deviceIntegrity?: { deviceRecognitionVerdict?: string[] };
}

/** Null when [payload] proves the request with [hash], otherwise what is missing. */
export function payloadProblem(payload: Payload, hash: string, now: number): string | null {
  const { requestDetails: request, appIntegrity: app, accountDetails: account, deviceIntegrity: device } = payload;
  if (request?.requestPackageName !== PACKAGE) return "another package";
  if (request.requestHash !== hash) return "another request";
  const age = now - Number(request.timestampMillis);
  if (!(Math.abs(age) <= MAX_AGE_MS)) return "an old token";
  if (app?.appRecognitionVerdict !== "PLAY_RECOGNIZED") return `app ${app?.appRecognitionVerdict}`;
  if (account?.appLicensingVerdict !== "LICENSED") return `licence ${account?.appLicensingVerdict}`;
  const labels = device?.deviceRecognitionVerdict ?? [];
  if (!labels.includes("MEETS_DEVICE_INTEGRITY")) return `device ${labels.join(",") || "without labels"}`;
  return null;
}

const base64Url = (bytes: Uint8Array) => btoa(String.fromCharCode(...bytes)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");

/** The signed claim that is exchanged for an access token. */
async function assertion(email: string, privateKey: string, now: number): Promise<string> {
  const part = (value: unknown) => base64Url(new TextEncoder().encode(JSON.stringify(value)));
  const seconds = Math.floor(now / 1000);
  const claim = { iss: email, scope: SCOPE, aud: OAUTH, iat: seconds, exp: seconds + 3600 };
  const unsigned = `${part({ alg: "RS256", typ: "JWT" })}.${part(claim)}`;
  const der = Uint8Array.from(atob(privateKey.replace(/-----[^-]+-----|\s/g, "")), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const signature = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned));
  return `${unsigned}.${base64Url(new Uint8Array(signature))}`;
}

/** Null when the server is not set up to check apps and was not told to go without. */
export function appCheck(config: AppCheckConfig, http: typeof fetch = fetch, now: () => number = Date.now) {
  if (!config.serviceAccount && !config.allowUnverified) return null;
  let access: { token: string; expires: number } | null = null;

  async function accessToken(): Promise<string> {
    if (access && now() < access.expires) return access.token;
    const { client_email, private_key } = JSON.parse(config.serviceAccount!);
    const response = await http(OAUTH, {
      method: "POST",
      body: new URLSearchParams({
        grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
        assertion: await assertion(client_email, private_key, now()),
      }),
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
    if (!response.ok) throw new Error(`sign-in answered ${response.status}`);
    const { access_token, expires_in } = await response.json();
    access = { token: access_token, expires: now() + (expires_in - 60) * 1000 };
    return access_token;
  }

  async function ask(token: string | null, body: string): Promise<AppVerdict> {
    if (!token) {
      console.log("app check: no token");
      return "refused";
    }
    try {
      const response = await http(`https://playintegrity.googleapis.com/v1/${PACKAGE}:decodeIntegrityToken`, {
        method: "POST",
        headers: { Authorization: `Bearer ${await accessToken()}`, "Content-Type": "application/json" },
        body: JSON.stringify({ integrityToken: token }),
        signal: AbortSignal.timeout(TIMEOUT_MS),
      });
      // 400 is a token Google did not make; the rest is a wrong setup, a spent quota or an outage.
      if (response.status === 400) {
        console.log("app check: not a token");
        return "refused";
      }
      if (!response.ok) throw new Error(`Google answered ${response.status}`);
      const payload: Payload = (await response.json()).tokenPayloadExternal ?? {};
      const problem = payloadProblem(payload, await sha256(body), now());
      console.log("app check:", problem ?? "passed", "version", payload.appIntegrity?.versionCode ?? "unknown");
      return problem === null ? "ok" : "refused";
    } catch (error) {
      console.error("app check failed", error instanceof Error ? error.message : "unknown");
      return "unavailable";
    }
  }

  /** [device] is the hashed id, [body] the request exactly as it came. */
  return async (token: string | null, body: string, device: string): Promise<AppVerdict> => {
    if (config.trustedDevices.includes(device)) return "ok";
    if (!config.serviceAccount) return "ok";
    const verdict = await ask(token, body);
    return config.allowUnverified ? "ok" : verdict;
  };
}

export function appCheckFromEnv() {
  return appCheck({
    serviceAccount: Deno.env.get("GOOGLE_SERVICE_ACCOUNT") || null,
    allowUnverified: Deno.env.get("ALLOW_UNVERIFIED_APPS") === "true",
    trustedDevices: (Deno.env.get("TRUSTED_DEVICES") ?? "").split(",").map((d) => d.trim()).filter((d) => /^[0-9a-f]{64}$/.test(d)),
  });
}
