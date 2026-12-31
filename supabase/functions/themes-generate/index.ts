import { accounting, env } from "../_shared/accounting.ts";
import { appCheckFromEnv } from "../_shared/integrity.ts";
import { askForObject } from "../_shared/openrouter.ts";
import { sha256 } from "../_shared/request.ts";
import { handle } from "./handler.ts";
import { REFINE, SYSTEM } from "./system.ts";

/** The exact version: an alias would change behaviour without a test. */
const MODEL = "meta/muse-ember-1.1";

const { store, account } = accounting("theme");

// Null: a plain deploy answers nobody until it can check the app.
const app = appCheckFromEnv();

// Tells in the log which prompt is live.
console.log("prompt", (await sha256(SYSTEM + REFINE)).slice(0, 16));

Deno.serve(async (request) => {
  if (!app) return Response.json({ error: "not_configured" }, { status: 503 });
  try {
    return await handle(request, {
      store,
      account,
      app,
      model: (messages) => askForObject(env("OPENROUTER_API_KEY"), Deno.env.get("THEMES_MODEL") ?? MODEL, messages),
    });
  } catch (error) {
    console.error("request failed", error instanceof Error ? error.message : "unknown");
    return Response.json({ error: "server" }, { status: 500 });
  }
});
