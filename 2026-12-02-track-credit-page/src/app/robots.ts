import type { MetadataRoute } from "next";
import { PUBLIC_SITE_URL } from "./sitemap";

export default function robots(): MetadataRoute.Robots {
  return {
    rules: { userAgent: "*", allow: "/", disallow: ["/api/", "/p"] },
    sitemap: `${PUBLIC_SITE_URL}/sitemap.xml`,
  };
}
