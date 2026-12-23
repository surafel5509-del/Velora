import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "VELORA admin",
  description: "Catalog, users, notifications and analytics for VELORA.",
  robots: { index: false, follow: false },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
