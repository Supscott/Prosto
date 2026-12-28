import * as acorn from "acorn";
import { checkBuilderCode } from "./check.js";
import { address } from "../_shared/request.ts";
import { answerProblem, type Deps, handle, parseInput, userMessage } from "./handler.ts";
import { SYSTEM } from "./system.ts";

const app = new URL("../../../app/src/main/", import.meta.url);

function equal(actual: unknown, expected: unknown) {
  if (JSON.stringify(actual) !== JSON.stringify(expected)) {
    throw new Error(`got ${JSON.stringify(actual)}, wanted ${JSON.stringify(expected)}`);
  }
}

const codeProblem = (code: string) => checkBuilderCode(acorn, code);
const script = (js: string | null = null) =>
  JSON.stringify({ status: "ok", css: "p { color: red !important; }", js });
const body = {
  requestId: "request-0001",
  deviceId: "a".repeat(64),
  mode: "create",
  prompt: "Make it red",
  origin: "https://example.com",
  path: "/",
  outline: "p",
};

function fake(replies: string[], status = "ok") {
  const finished: boolean[] = [];
  const asked: number[] = [];
  const deps: Deps = {
    codeProblem,
    account: (token) => Promise.resolve(token === "good" ? "user-1" : null),
    app: (token) => Promise.resolve(token === "forged" ? "refused" : token === "late" ? "unavailable" : "ok"),
    model: (messages) => {
      asked.push(messages.length);
      return Promise.resolve({ content: replies.shift()!, tokens: 10, cost: 0.001 });
    },
    store: {
      addressAllowed: (a) => Promise.resolve(a !== "6.6.6.6"),
      begin: () => Promise.resolve(status),
      finish: (a) => {
        finished.push(a.ok);
        return Promise.resolve(2);
      },
      release: () => Promise.resolve(3),
    },
  };
  return { deps, finished, asked };
}

const post = (deps: Deps, value: unknown, token = "good") =>
  handle(
    new Request("http://localhost", { method: "POST", headers: { Authorization: `Bearer ${token}` }, body: JSON.stringify(value) }),
    deps,
  );

Deno.test("no account, no answer and no call to the model", async () => {
  const { deps, asked } = fake([]);
  equal([(await post(deps, body, "stale")).status, (await post(deps, body, "")).status, asked], [401, 401, []]);
});

Deno.test("a usable script is returned and charged", async () => {
  const { deps, finished } = fake([script()]);
  const response = await post(deps, body);
  equal([response.status, (await response.json()).remaining, finished], [200, 2, [true]]);
});

Deno.test("refused code is corrected once and never sent to the phone", async () => {
  const bad = script("fetch('/x')");
  const { deps, finished, asked } = fake([bad, bad]);
  const response = await post(deps, body);
  equal([response.status, await response.json(), finished, asked], [422, { error: "unsafe" }, [false], [2, 4]]);
});

Deno.test("an answer that it cannot be done is free", async () => {
  const { deps, finished } = fake([JSON.stringify({ status: "unsupported", summary: "no" })]);
  equal([(await post(deps, body)).status, finished], [200, [false]]);
});

Deno.test("a refusal by the limits asks the model nothing", async () => {
  for (const [status, code] of [["limit", 402], ["rate", 429], ["cap", 503], ["unknown_script", 403]] as const) {
    const { deps, asked } = fake([], status);
    equal([(await post(deps, body)).status, asked], [code, []]);
  }
});

Deno.test("anything that is not the app's request is refused", async () => {
  const { deps } = fake([]);
  const wrong = [
    { ...body, prompt: "x".repeat(501) },
    { ...body, path: "/a?token=1" },
    { ...body, origin: "https://example.com/path" },
    { ...body, deviceId: "me" },
    { ...body, mode: "repair" },
    { ...body, outline: 1 },
  ];
  for (const value of wrong) equal((await post(deps, value)).status, 400);
});

Deno.test("the server refuses external loads and long code", () => {
  const css = (value: string) => answerProblem(JSON.stringify({ status: "ok", css: value, js: null }), codeProblem);
  equal(css("a { background: url(https://x.example/a.png) }"), "the css loads an external resource");
  equal(css("a".repeat(20_481)), "the code is longer than 20 KB");
  equal(css("a { color: red }"), null);
});

Deno.test("the prompt is the app's", async () => {
  const kotlin = await Deno.readTextFile(new URL("java/com/jestk/browser/engine/builder/BuilderGenerator.kt", app));
  const literal = kotlin.split('val SYSTEM =')[1].split('"""')[1];
  const lines = literal.split("\n").slice(1, -1);
  const indent = Math.min(...lines.filter((l) => l.trim()).map((l) => l.length - l.trimStart().length));
  equal(lines.map((l) => l.slice(indent)).join("\n"), SYSTEM);
});

Deno.test("the code check is the app's", async () => {
  const source = await Deno.readTextFile(new URL("assets/builder/check.js", app));
  const copy = await Deno.readTextFile(new URL("./check.js", import.meta.url));
  equal(copy.slice(copy.indexOf("\n") + 1), source + "export { checkBuilderCode };\n");
});

Deno.test("a change tells the model what was asked before, in the app's words", async () => {
  const input = parseInput({
    ...body,
    mode: "refine",
    previousCss: "",
    history: ["Hide the header", "Sepia"],
    previousDark: true,
    previousSepia: true,
  })!;
  const message = userMessage(input);
  equal(message.includes("- Hide the header\n- Sepia\n"), true);
  const kotlin = await Deno.readTextFile(new URL("java/com/jestk/browser/engine/builder/BuilderGenerator.kt", app));
  const fixed = message.split("\n").filter((line) => /^The (request|user|app)/.test(line));
  equal([fixed.length, fixed.filter((line) => !kotlin.includes(`"${line}"`))], [4, []]);
});

Deno.test("an address over its daily limit never reaches the model", async () => {
  const { deps, asked } = fake([script()]);
  const request = new Request("http://x", {
    method: "POST",
    headers: { "Authorization": "Bearer good", "cf-connecting-ip": "6.6.6.6" },
    body: JSON.stringify(body),
  });
  const response = await handle(request, deps);
  equal([response.status, asked.length], [429, 0]);
});

Deno.test("an IPv6 address counts as its /64", () => {
  const of = (ip: string) => address(new Headers({ "cf-connecting-ip": ip }));
  equal(of("2001:db8:1:2:3:4:5:6"), "2001:db8:1:2");
  equal(of("2001:db8::7"), "2001:db8:0:0");
  equal(address(new Headers({ "x-forwarded-for": "1.1.1.1, 2.2.2.2" })), "2.2.2.2");
});

Deno.test("only the real app reaches the limits and the model", async () => {
  for (const [token, code] of [["forged", 412], ["late", 503]] as const) {
    const { deps, asked } = fake([]);
    const request = new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer good", "X-Integrity-Token": token },
      body: JSON.stringify(body),
    });
    equal([(await handle(request, deps)).status, asked], [code, []]);
  }
});
