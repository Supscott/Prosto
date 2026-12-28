import { appCheck, type AppCheckConfig, payloadProblem } from "./integrity.ts";
import { sha256 } from "./request.ts";

function equal(actual: unknown, expected: unknown) {
  if (JSON.stringify(actual) !== JSON.stringify(expected)) throw new Error(`got ${JSON.stringify(actual)}, wanted ${JSON.stringify(expected)}`);
}

const NOW = 1_800_000_000_000;
const BODY = '{"prompt":"Сепия"}';
const hash = await sha256(BODY);
const good = {
  requestDetails: { requestPackageName: "com.jestk.browser", requestHash: hash, timestampMillis: String(NOW - 5_000) },
  appIntegrity: { appRecognitionVerdict: "PLAY_RECOGNIZED", versionCode: "27" },
  accountDetails: { appLicensingVerdict: "LICENSED" },
  deviceIntegrity: { deviceRecognitionVerdict: ["MEETS_DEVICE_INTEGRITY"] },
};

const pair = await crypto.subtle.generateKey(
  { name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" },
  true,
  ["sign", "verify"],
);
const pem = btoa(String.fromCharCode(...new Uint8Array(await crypto.subtle.exportKey("pkcs8", pair.privateKey))));
const serviceAccount = JSON.stringify({
  client_email: "check@example.iam.gserviceaccount.com",
  private_key: `-----BEGIN PRIVATE KEY-----\n${pem.replace(/(.{64})/g, "$1\n")}\n-----END PRIVATE KEY-----\n`,
});

/** Google as the check sees it: [answer] is what reading the token gives. */
function google(answer: () => Response) {
  const calls: { url: string; init: RequestInit }[] = [];
  const http = ((url: string, init: RequestInit) => {
    calls.push({ url, init });
    return Promise.resolve(url.includes("oauth2") ? Response.json({ access_token: "access", expires_in: 3600 }) : answer());
  }) as typeof fetch;
  return { calls, http };
}

const check = (config: Partial<AppCheckConfig>, http: typeof fetch) =>
  appCheck({ serviceAccount, allowUnverified: false, trustedDevices: [], ...config }, http, () => NOW)!;
const passed = () => Response.json({ tokenPayloadExternal: good });

Deno.test("only Prosto from Google Play on a real phone, for this request, passes", () => {
  equal(payloadProblem(good, hash, NOW), null);
  const wrong = [
    {},
    { ...good, requestDetails: { ...good.requestDetails, requestPackageName: "com.other" } },
    { ...good, requestDetails: { ...good.requestDetails, requestHash: "other" } },
    { ...good, requestDetails: { ...good.requestDetails, timestampMillis: String(NOW - 3_600_000) } },
    { ...good, requestDetails: { ...good.requestDetails, timestampMillis: undefined } },
    { ...good, appIntegrity: { appRecognitionVerdict: "UNRECOGNIZED_VERSION" } },
    { ...good, accountDetails: { appLicensingVerdict: "UNLICENSED" } },
    { ...good, accountDetails: { appLicensingVerdict: "UNEVALUATED" } },
    { ...good, deviceIntegrity: {} },
  ];
  equal(wrong.filter((payload) => payloadProblem(payload, hash, NOW) === null), []);
});

Deno.test("signs in with the service account once and reads each token", async () => {
  const { calls, http } = google(passed);
  const app = check({}, http);
  equal([await app("t1", BODY, "d"), await app("t2", BODY, "d")], ["ok", "ok"]);
  equal(calls.map((c) => new URL(c.url).host), ["oauth2.googleapis.com", "playintegrity.googleapis.com", "playintegrity.googleapis.com"]);
  equal([calls[1].init.body, new Headers(calls[1].init.headers).get("Authorization")], ['{"integrityToken":"t1"}', "Bearer access"]);
  const [head, claim, signature] = (calls[0].init.body as URLSearchParams).get("assertion")!.split(".");
  const bytes = Uint8Array.from(atob(signature.replace(/-/g, "+").replace(/_/g, "/")), (c) => c.charCodeAt(0));
  equal(await crypto.subtle.verify("RSASSA-PKCS1-v1_5", pair.publicKey, bytes, new TextEncoder().encode(`${head}.${claim}`)), true);
});

Deno.test("no token, a forged one and one for another request are refused", async () => {
  equal(await check({}, google(passed).http)(null, BODY, "d"), "refused");
  equal(await check({}, google(() => new Response("", { status: 400 })).http)("t", BODY, "d"), "refused");
  equal(await check({}, google(passed).http)("t", BODY + " ", "d"), "refused");
});

Deno.test("nobody gets in while Google does not answer", async () => {
  for (const status of [403, 429, 500]) equal(await check({}, google(() => new Response("", { status })).http)("t", BODY, "d"), "unavailable");
  equal(await check({ serviceAccount: "not json" }, google(passed).http)("t", BODY, "d"), "unavailable");
});

Deno.test("the test switch lets everyone in but still asks; a trusted device needs no token", async () => {
  const open = google(() => new Response("", { status: 400 }));
  equal([await check({ allowUnverified: true }, open.http)("t", BODY, "d"), open.calls.length], ["ok", 2]);
  const closed = google(passed);
  const app = check({ trustedDevices: ["mine"] }, closed.http);
  equal([await app(null, BODY, "mine"), await app(null, BODY, "other"), closed.calls.length], ["ok", "refused", 0]);
  equal(await check({ serviceAccount: null, allowUnverified: true }, closed.http)(null, BODY, "d"), "ok");
});

Deno.test("a server that is not set up answers nobody", () => {
  equal(appCheck({ serviceAccount: null, allowUnverified: false, trustedDevices: ["mine"] }), null);
});
