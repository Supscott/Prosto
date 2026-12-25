import { createClient } from "@supabase/supabase-js";
import * as acorn from "acorn";
import { checkBuilderCode } from "./check.js";
import { DEFAULT_MODEL, type Deps, handle, type Limits, type Store } from "./handler.ts";
import { schema } from "./schema.ts";

function env(name: string): string {
  const value = Deno.env.get(name);
  if (!value) throw new Error(`${name} is not set`);
  return value;
}

const limits: Limits = {
  free: Number(Deno.env.get("FREE_GENERATIONS") ?? 3),
  hourly: Number(Deno.env.get("HOURLY_LIMIT") ?? 20),
  dailyCapUsd: Number(Deno.env.get("DAILY_CAP_USD") ?? 2),
  releasesPerDay: 3,
};

const db = createClient(env("SUPABASE_URL"), JSON.parse(env("SUPABASE_SECRET_KEYS"))["default"]);

async function rpc<T>(name: string, args: Record<string, unknown>): Promise<T> {
  const { data, error } = await db.rpc(name, args);
  if (error) throw new Error(`${name}: ${error.message}`);
  return data as T;
}

const store: Store = {
  begin: async (a) =>
    (await rpc<{ status: string }>("builder_begin", {
      p_request_id: a.requestId,
      p_device: a.device,
      p_user: a.user,
      p_mode: a.mode,
      p_input_hash: a.inputHash,
      p_script_hash: a.scriptHash,
      p_is_retry: a.isRetry,
      p_free: limits.free,
      p_hourly: limits.hourly,
      p_daily_cap: limits.dailyCapUsd,
      p_call_estimate: 0.01,
    })).status,
  finish: (a) =>
    rpc<number>("builder_finish", {
      p_request_id: a.requestId,
      p_device: a.device,
      p_user: a.user,
      p_ok: a.ok,
      p_script_hash: a.scriptHash,
      p_tokens: a.tokens,
      p_cost: a.cost,
      p_free: limits.free,
    }),
  release: (requestId, device, user) =>
    rpc<number>("builder_release", {
      p_request_id: requestId,
      p_device: device,
      p_user: user,
      p_daily: limits.releasesPerDay,
      p_free: limits.free,
    }),
};

const account: Deps["account"] = async (token) => {
  const { data, error } = await db.auth.getUser(token);
  // Auth being down is not a bad token: the app would make itself a second account.
  if (error && (error.status ?? 500) >= 500) throw new Error(`auth: ${error.message}`);
  return data.user?.id ?? null;
};

const model: Deps["model"] = async (messages, allowsJavaScript) => {
  const response = await fetch("https://openrouter.ai/api/v1/chat/completions", {
    method: "POST",
    headers: { "Authorization": `Bearer ${env("OPENROUTER_API_KEY")}`, "Content-Type": "application/json" },
    signal: AbortSignal.timeout(60_000),
    body: JSON.stringify({
      model: Deno.env.get("BUILDER_MODEL") ?? DEFAULT_MODEL,
      messages,
      max_tokens: 6000,
      temperature: 0.2,
      reasoning: { enabled: false },
      // Only providers that keep no data and honour the schema.
      provider: { data_collection: "deny", require_parameters: true },
      response_format: { type: "json_schema", json_schema: { name: "user_script", strict: true, schema: schema(allowsJavaScript) } },
      usage: { include: true },
    }),
  });
  if (!response.ok) throw new Error(`OpenRouter answered ${response.status}`);
  const data = await response.json();
  const content = data.choices?.[0]?.message?.content;
  if (typeof content !== "string") throw new Error("OpenRouter sent no answer");
  return { content, tokens: data.usage?.total_tokens ?? 0, cost: data.usage?.cost ?? 0.01 };
};

// The function answers only where that was chosen on purpose: a plain deploy stays closed.
const unverified = Deno.env.get("ALLOW_UNVERIFIED_APPS") === "true";

Deno.serve(async (request) => {
  if (!unverified) return Response.json({ error: "not_configured" }, { status: 503 });
  try {
    return await handle(request, { store, account, model, codeProblem: (code) => checkBuilderCode(acorn, code) });
  } catch (error) {
    console.error("request failed", error instanceof Error ? error.message : "unknown");
    return Response.json({ error: "server" }, { status: 500 });
  }
});
