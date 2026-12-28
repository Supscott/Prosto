import { accounting, env } from "../_shared/accounting.ts";
import { askForObject } from "../_shared/openrouter.ts";
import { handle } from "./handler.ts";

/** The exact version: an alias would change behaviour without a test. */
const MODEL = "meta/muse-ember-1.1";

const { store, account } = accounting("theme");

// As in scripts-generate: a plain deploy stays closed.
const unverified = Deno.env.get("ALLOW_UNVERIFIED_APPS") === "true";

Deno.serve(async (request) => {
  if (!unverified) return Response.json({ error: "not_configured" }, { status: 503 });
  try {
    return await handle(request, {
      store,
      account,
      model: (messages) => askForObject(env("OPENROUTER_API_KEY"), Deno.env.get("THEMES_MODEL") ?? MODEL, messages),
    });
  } catch (error) {
    console.error("request failed", error instanceof Error ? error.message : "unknown");
    return Response.json({ error: "server" }, { status: 500 });
  }
});
