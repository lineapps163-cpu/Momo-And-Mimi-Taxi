import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Momo & Mimi Taxi Admin",
  description: "Operations dashboard for Momo & Mimi Taxi",
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="my">
      <body>{children}</body>
    </html>
  );
}
