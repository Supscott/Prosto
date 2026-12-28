// What every generator does with a request.

export async function sha256(value: string): Promise<string> {
  const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(bytes), (b) => b.toString(16).padStart(2, "0")).join("");
}

/** The caller's address. Cloudflare sets `cf-connecting-ip` itself and refuses a request that brings one. */
export function address(headers: Headers): string {
  const ip = headers.get("cf-connecting-ip") ?? headers.get("x-forwarded-for")?.split(",").pop()?.trim() ?? "";
  if (!ip.includes(":")) return ip;
  // One IPv6 subscriber has a whole /64: the first four groups.
  const [head, tail] = ip.split("::");
  const groups = head ? head.split(":") : [];
  if (tail !== undefined) {
    const after = tail ? tail.split(":") : [];
    groups.push(...Array(Math.max(0, 8 - groups.length - after.length)).fill("0"), ...after);
  }
  return groups.slice(0, 4).join(":");
}

export function json(status: number, body: unknown): Response {
  return Response.json(body, { status });
}
