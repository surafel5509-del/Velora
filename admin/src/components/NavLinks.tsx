"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";

/** Sidebar navigation, with the current section highlighted. */
const LINKS: Array<{ href: string; label: string }> = [
  { href: "/dashboard", label: "Dashboard" },
  { href: "/movies", label: "Movies" },
  { href: "/series", label: "Series & episodes" },
  { href: "/categories", label: "Categories" },
  { href: "/banners", label: "Banners" },
  { href: "/users", label: "Users" },
  { href: "/notifications", label: "Notifications" },
];

export function NavLinks() {
  const pathname = usePathname();
  return (
    <nav className="nav">
      {LINKS.map((link) => {
        const active = pathname === link.href || pathname.startsWith(`${link.href}/`);
        return (
          <Link key={link.href} href={link.href} className={active ? "active" : undefined}>
            {link.label}
          </Link>
        );
      })}
    </nav>
  );
}
