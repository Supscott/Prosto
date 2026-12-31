// The one way to the model, for every function that generates something.

export interface Reply {
  content: string;
  tokens: number;
  cost: number;
}

export type Message = { role: "system" | "user" | "assistant"; content: string };

/** The exact version: an alias would change behaviour without a test. */
export const DEFAULT_MODEL = "deepseek/deepseek-v4.1-flash-1214";

/** An answer in the given JSON schema, and what it cost. */
export function askModel(apiKey: string, model: string, messages: Message[], schemaName: string, schema: unknown): Promise<Reply> {
  return ask(apiKey, {
    model,
    messages,
    // The reasoning counts towards it: a hard request once took 6771.
    max_tokens: 16_000,
    temperature: 0.2,
    response_format: { type: "json_schema", json_schema: { name: schemaName, strict: true, schema } },
  }, 60_000);
}

/** Any JSON object: for an answer too free for a schema, such as a theme. */
export function askForObject(apiKey: string, model: string, messages: Message[]): Promise<Reply> {
  return ask(apiKey, { model, messages, max_tokens: 40_000, temperature: 0.7, response_format: { type: "json_object" } }, 110_000);
}

async function ask(apiKey: string, request: Record<string, unknown>, timeout: number): Promise<Reply> {
  const response = await fetch("https://openrouter.ai/api/v1/chat/completions", {
    method: "POST",
    headers: { "Authorization": `Bearer ${apiKey}`, "Content-Type": "application/json" },
    signal: AbortSignal.timeout(timeout),
    body: JSON.stringify({
      ...request,
      reasoning: { effort: "low" },
      // Only providers that keep no data and honour every parameter.
      provider: { data_collection: "deny", require_parameters: true },
      usage: { include: true },
    }),
  });
  if (!response.ok) throw new Error(`OpenRouter answered ${response.status}`);
  const data = await response.json();
  const content = data.choices?.[0]?.message?.content;
  if (typeof content !== "string") throw new Error("OpenRouter sent no answer");
  return { content, tokens: data.usage?.total_tokens ?? 0, cost: data.usage?.cost ?? 0.01 };
}
