import { NextResponse } from "next/server";
import { normalizePage, validatePage } from "@/lib/page-data";
import { getPage, getStore, hashKey, newEditKey, newSlug } from "@/lib/store";

// POST: 新規作成 → { slug, editKey }
// PUT : { slug, editKey, page } で更新(ログイン不要。編集キーを知っている人だけ更新可)

export async function POST(req: Request) {
  const db = getStore();
  if (!db) return NextResponse.json({ error: "storage_disabled" }, { status: 503 });

  const body = await req.json().catch(() => null);
  const page = normalizePage(body?.page);
  const errors = validatePage(page);
  if (errors.length) return NextResponse.json({ error: "invalid", errors }, { status: 400 });

  const editKey = newEditKey();
  for (let i = 0; i < 3; i++) {
    const slug = newSlug();
    const { error } = await db
      .from("track_pages")
      .insert({ slug, data: page, edit_key_hash: hashKey(editKey) });
    if (!error) return NextResponse.json({ slug, editKey });
    if (error.code !== "23505") {
      return NextResponse.json({ error: "db_error" }, { status: 500 });
    }
  }
  return NextResponse.json({ error: "slug_conflict" }, { status: 500 });
}

export async function PUT(req: Request) {
  const db = getStore();
  if (!db) return NextResponse.json({ error: "storage_disabled" }, { status: 503 });

  const body = await req.json().catch(() => null);
  const slug = typeof body?.slug === "string" ? body.slug : "";
  const editKey = typeof body?.editKey === "string" ? body.editKey : "";
  const page = normalizePage(body?.page);
  const errors = validatePage(page);
  if (!slug || !editKey) return NextResponse.json({ error: "missing_key" }, { status: 400 });
  if (errors.length) return NextResponse.json({ error: "invalid", errors }, { status: 400 });

  const { data, error } = await db
    .from("track_pages")
    .update({ data: page, updated_at: new Date().toISOString() })
    .eq("slug", slug)
    .eq("edit_key_hash", hashKey(editKey))
    .select("slug");
  if (error) return NextResponse.json({ error: "db_error" }, { status: 500 });
  if (!data?.length) return NextResponse.json({ error: "forbidden" }, { status: 403 });
  return NextResponse.json({ slug });
}

export async function GET(req: Request) {
  // ?slug= があれば編集用にページデータを返す。無ければ保存モード判定用。
  const slug = new URL(req.url).searchParams.get("slug");
  if (!slug) return NextResponse.json({ storage: getStore() !== null });
  const stored = await getPage(slug);
  if (!stored) return NextResponse.json({ error: "not_found" }, { status: 404 });
  return NextResponse.json({ page: stored.data });
}
