// Accounts, limits and spending of everything generated, over the builder_* database functions.
import { createClient } from "@supabase/supabase-js";

export interface Limits {
  free: number;
  hourly: number;
  dailyCapUsd: number;
  releasesPerDay: number;
  addressDaily: number;
}

export interface Store {
  /** Counts a call from an address; false when it has had too many today. */
  addressAllowed(address: string): Promise<boolean>;
  begin(args: {
    requestId: string;
    device: string;
    user: string;
    mode: string;
    inputHash: string;
    scriptHash: string;
    isRetry: boolean;
  }): Promise<string>;
  finish(args: {
    requestId: string;
    device: string;
    user: string;
    ok: boolean;
    scriptHash: string;
    tokens: number;
    cost: number;
  }): Promise<number>;
  release(requestId: string, device: string, user: string): Promise<number>;
}

/** The HTTP status of each way [Store.begin] says no. */
export const REFUSALS: Record<string, number> = { limit: 402, unknown_script: 403, duplicate: 409, rate: 429, cap: 503 };

export function env(name: string): string {
  const value = Deno.env.get(name);
  if (!value) throw new Error(`${name} is not set`);
  return value;
}

export function accounting() {
  const limits: Limits = {
    free: Number(Deno.env.get("FREE_GENERATIONS") ?? 3),
    hourly: Number(Deno.env.get("HOURLY_LIMIT") ?? 20),
    dailyCapUsd: Number(Deno.env.get("DAILY_CAP_USD") ?? 2),
    releasesPerDay: 3,
    addressDaily: Number(Deno.env.get("ADDRESS_DAILY_LIMIT") ?? 100),
  };
  const db = createClient(env("SUPABASE_URL"), JSON.parse(env("SUPABASE_SECRET_KEYS"))["default"]);

  async function rpc<T>(name: string, args: Record<string, unknown>): Promise<T> {
    const { data, error } = await db.rpc(name, args);
    if (error) throw new Error(`${name}: ${error.message}`);
    return data as T;
  }

  // Salted with a secret, or the few IPv4 addresses could be found again from their hashes.
  const salt = env("SUPABASE_SECRET_KEYS");
  const store: Store = {
    addressAllowed: async (address) => {
      const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(salt + address));
      const hash = Array.from(new Uint8Array(bytes), (b) => b.toString(16).padStart(2, "0")).join("");
      return await rpc<boolean>("builder_ip_hit", { p_ip: hash, p_daily: limits.addressDaily });
    },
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

  /** The account a token belongs to, or null. */
  const account = async (token: string): Promise<string | null> => {
    const { data, error } = await db.auth.getUser(token);
    // Auth being down is not a bad token: the app would make itself a second account.
    if (error && (error.status ?? 500) >= 500) throw new Error(`auth: ${error.message}`);
    return data.user?.id ?? null;
  };

  return { store, account };
}
