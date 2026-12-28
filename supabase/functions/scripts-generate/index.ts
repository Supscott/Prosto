import * as acorn from "acorn";
import { accounting, env } from "../_shared/accounting.ts";
import { appCheckFromEnv } from "../_shared/integrity.ts";
import { askModel, DEFAULT_MODEL } from "../_shared/openrouter.ts";
import { checkBuilderCode } from "./check.js";
import { type Deps, handle } from "./handler.ts";
import { schema } from "./schema.ts";

const { store, account } = accounting();

const model: Deps["model"] = (messages, allowsJavaScript) =>
  askModel(env("OPENROUTER_API_KEY"), Deno.env.get("BUILDER_MODEL") ?? DEFAULT_MODEL, messages, "user_script", schema(allowsJavaScript));

// Null: a plain deploy answers nobody until it can check the app.
const app = appCheckFromEnv();

Deno.serve(async (request) => {
  if (!app) return Response.json({ error: "not_configured" }, { status: 503 });
  try {
    return await handle(request, { store, account, app, model, codeProblem: (code) => checkBuilderCode(acorn, code) });
  } catch (error) {
    console.error("request failed", error instanceof Error ? error.message : "unknown");
    return Response.json({ error: "server" }, { status: 500 });
  }
});
