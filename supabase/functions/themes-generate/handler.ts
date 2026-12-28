import { REFUSALS, type Store } from "../_shared/accounting.ts";
import { APP_REFUSALS, type AppVerdict } from "../_shared/integrity.ts";
import type { Message, Reply } from "../_shared/openrouter.ts";
import { address, json, sha256 } from "../_shared/request.ts";
import { REFINE, SYSTEM } from "./system.ts";

export interface Deps {
  store: Store;
  /** The account a token belongs to, or null. */
  account(token: string): Promise<string | null>;
  /** Whether the request comes from the real app: Google's token, the body as sent and the hashed device. */
  app(token: string | null, body: string, device: string): Promise<AppVerdict>;
  model(messages: Message[]): Promise<Reply>;
}

/** A theme is about 20 KB; one that was changed many times has grown a little. */
const MAX_THEME = 80_000;
const MAX_BODY = 200_000;
const MAX_PROMPT = 500;
const LANGUAGES = ["ru", "en", "es", "de", "fr", "pt-BR", "tr"];
const COLORS = ["background", "surface", "ink", "muted", "accent"];

interface Input {
  requestId: string;
  deviceId: string;
  prompt: string;
  language: string;
  /** Set for a change: the finished theme, and the requests it came from, oldest first. */
  theme: string | null;
  history: string[];
  retry: { answer: string; problem: string } | null;
}

function text(value: unknown, max: number): string | null {
  return typeof value === "string" && value.length <= max ? value : null;
}

/** Null for anything that is not a request of the app's. */
export function parseInput(raw: unknown): Input | null {
  if (typeof raw !== "object" || raw === null) return null;
  const body = raw as Record<string, unknown>;
  const requestId = text(body.requestId, 64);
  const deviceId = text(body.deviceId, 64);
  const prompt = text(body.prompt, MAX_PROMPT)?.trim();
  if (!requestId || !/^[A-Za-z0-9-]{8,64}$/.test(requestId)) return null;
  if (!deviceId || !/^[0-9a-f]{64}$/.test(deviceId) || !prompt) return null;
  const theme = body.theme === undefined || body.theme === null ? null : text(body.theme, MAX_THEME);
  if (theme === null && body.theme !== undefined && body.theme !== null) return null;
  if (theme !== null && object(theme) === null) return null;
  const retry = body.retry as Record<string, unknown> | undefined | null;
  const answer = retry ? text(retry.answer, MAX_THEME) : null;
  const problem = retry ? text(retry.problem, 1_000) : null;
  if (retry && (answer === null || problem === null)) return null;
  const history = Array.isArray(body.history) ? body.history : [];
  return {
    requestId,
    deviceId,
    prompt,
    language: LANGUAGES.find((l) => l === body.language) ?? "en",
    theme,
    history: history.filter((s): s is string => typeof s === "string" && s.length <= MAX_PROMPT).slice(-5),
    retry: answer !== null && problem !== null ? { answer, problem } : null,
  };
}

function object(content: string): Record<string, unknown> | null {
  try {
    const value = JSON.parse(content.trim());
    return typeof value === "object" && value !== null && !Array.isArray(value) ? value : null;
  } catch {
    return null;
  }
}

/** The app reads a theme leniently and paints it by its own rules; here only what it cannot do without. */
export function answerProblem(content: string, isChange: boolean): string | null {
  if (content.length > MAX_THEME) return "the answer is too long";
  const answer = object(content);
  if (!answer) return "the reply is not a JSON object";
  const palette = answer.palette as Record<string, unknown> | undefined;
  if (isChange) return Object.keys(answer).some((key) => key !== "summary" && key !== "wishes") ? null : "nothing was changed";
  const missing = COLORS.filter((name) => typeof palette?.[name] !== "string");
  if (missing.length) return `palette lacks ${missing.join(", ")}`;
  const parts = answer.parts as Record<string, unknown> | undefined;
  if (typeof parts !== "object" || parts === null || !["homeBackground", "dock", "menu"].every((name) => name in parts)) {
    return "parts must have at least homeBackground, dock and menu";
  }
  return null;
}

export function messagesFor(input: Input): Message[] {
  if (input.theme === null) {
    return [{ role: "system", content: SYSTEM }, { role: "user", content: `Request: ${input.prompt}\nBrowser language: ${input.language}` }];
  }
  const lines = [
    ...(input.history.length ? ["The user's earlier requests, oldest first:", ...input.history.map((request) => `- ${request}`)] : []),
    `Browser language: ${input.language}`,
    `Current theme: ${input.theme}`,
    `Wish: ${input.prompt}`,
  ];
  return [{ role: "system", content: `${SYSTEM}\n\n${REFINE}` }, { role: "user", content: lines.join("\n") }];
}

export async function handle(request: Request, deps: Deps): Promise<Response> {
  if (request.method !== "POST") return json(405, { error: "method" });
  const raw = await request.text();
  if (raw.length > MAX_BODY) return json(413, { error: "too_large" });
  const token = request.headers.get("Authorization")?.match(/^Bearer (\S+)$/)?.[1];
  const user = token ? await deps.account(token) : null;
  if (!user) return json(401, { error: "account" });
  const body = object(raw);
  if (!body) return json(400, { error: "bad_request" });

  if (body.release === true) {
    const { requestId, deviceId } = body;
    if (typeof requestId !== "string" || typeof deviceId !== "string") return json(400, { error: "bad_request" });
    return json(200, { remaining: await deps.store.release(requestId, await sha256(deviceId), user) });
  }

  const input = parseInput(body);
  if (!input) return json(400, { error: "bad_request" });
  if (!await deps.store.addressAllowed(address(request.headers))) return json(429, { error: "rate" });
  const device = await sha256(input.deviceId);
  const verdict = await deps.app(request.headers.get("X-Integrity-Token"), raw, device);
  if (verdict !== "ok") {
    const [code, error] = APP_REFUSALS[verdict];
    return json(code, { error });
  }
  const mode = input.theme === null ? "create" : "refine";
  const inputHash = await sha256(JSON.stringify([mode, input.prompt, input.theme]));
  const status = await deps.store.begin({
    requestId: input.requestId,
    device,
    user,
    mode,
    inputHash,
    scriptHash: "",
    isRetry: input.retry !== null,
  });
  if (status !== "ok") return json(REFUSALS[status] ?? 500, { error: status });

  const messages = messagesFor(input);
  const correct = (answer: string, problem: string) =>
    messages.push(
      { role: "assistant", content: answer },
      { role: "user", content: `That answer failed a check: ${problem}. Send the whole corrected JSON object.` },
    );
  if (input.retry) correct(input.retry.answer, input.retry.problem);

  let tokens = 0;
  let cost = 0;
  const finish = (ok: boolean) =>
    deps.store.finish({ requestId: input.requestId, device, user, ok, scriptHash: "", tokens, cost });
  try {
    const reply = await deps.model(messages);
    tokens = reply.tokens;
    cost = reply.cost;
    const problem = answerProblem(reply.content, mode === "refine");
    if (problem === null) return json(200, { content: reply.content.trim(), remaining: await finish(true) });
    console.error("the answer was refused", problem);
  } catch (error) {
    console.error("model call failed", error instanceof Error ? error.message : "unknown");
    await finish(false);
    return json(502, { error: "model" });
  }
  // Not charged, so the app may simply ask once more.
  await finish(false);
  return json(422, { error: "invalid" });
}
