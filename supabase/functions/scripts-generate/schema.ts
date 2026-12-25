/** The same schema as BuilderAnswer.schema in the app. */
export function schema(allowsJavaScript: boolean) {
  const text = { type: "string" };
  const list = { type: "array", items: text };
  const properties = {
    status: { type: "string", enum: ["ok", "unsupported", "need_clarification"] },
    dark: { type: "boolean" },
    tone: { type: "string", enum: ["none", "sepia"] },
    name: text,
    summary: text,
    type: { type: "string", enum: allowsJavaScript ? ["css", "js"] : ["css"] },
    paths: list,
    selectors: list,
    css: text,
    js: { type: allowsJavaScript ? ["string", "null"] : "null" },
    warnings: list,
  };
  return { type: "object", properties, required: Object.keys(properties), additionalProperties: false };
}
