import "server-only";
import { createClient, type SupabaseClient } from "@supabase/supabase-js";
import { createHash, randomBytes } from "node:crypto";
import type { PageData } from "./page-data";

// Supabase は任意。環境変数が無ければ null を返し、UIは「URL共有モード」で動く。
let client: SupabaseClient | null | undefined;

export function getStore(): SupabaseClient | null {
  if (client !== undefined) return client;
  const url = process.env.SUPABASE_URL;
  const key = process.env.SUPABASE_SERVICE_ROLE_KEY;
  client = url && key ? createClient(url, key, { auth: { persistSession: false } }) : null;
  return client;
}

const ALPHABET = "abcdefghijkmnpqrstuvwxyz23456789"; // 紛らわしい文字を除外

export function newSlug(len = 7): string {
  const bytes = randomBytes(len);
  return Array.from(bytes, (b) => ALPHABET[b % ALPHABET.length]).join("");
}

export function newEditKey(): string {
  return randomBytes(18).toString("base64url");
}

export function hashKey(key: string): string {
  return createHash("sha256").update(key).digest("hex");
}

export interface StoredPage {
  slug: string;
  data: PageData;
  is_pro: boolean;
  views: number;
}

export async function getPage(slug: string): Promise<StoredPage | null> {
  const db = getStore();
  if (!db || !/^[a-z0-9-]{3,32}$/.test(slug)) return null;
  const { data, error } = await db
    .from("track_pages")
    .select("slug,data,is_pro,views")
    .eq("slug", slug)
    .maybeSingle();
  if (error || !data) return null;
  return data as StoredPage;
}

export async function countView(slug: string): Promise<void> {
  const db = getStore();
  if (!db) return;
  await db.rpc("increment_track_page_views", { p_slug: slug });
}
