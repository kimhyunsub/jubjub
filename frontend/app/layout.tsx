import type { Metadata } from "next";
import { Geist, Geist_Mono } from "next/font/google";
import SiteHeader from "@/components/layout/SiteHeader";
import { Toaster } from "@/components/ui/sonner";
import "./globals.css";

const geistSans = Geist({
  variable: "--font-geist-sans",
  subsets: ["latin"],
});

const geistMono = Geist_Mono({
  variable: "--font-geist-mono",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  title: {
    default: "공매딜스캔 — 온비드 아파트 공매 매물 스캔",
    template: "%s — 공매딜스캔",
  },
  description:
    "법원경매 말고 공매만 — 온비드(KAMCO) 아파트 공매 매물을 빠르게 스캔. 감정가 1~10억대 소액 투자자용",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html
      lang="ko"
      className={`${geistSans.variable} ${geistMono.variable} h-full antialiased`}
    >
      <body className="min-h-full flex flex-col bg-gray-50">
        <SiteHeader />
        {children}
        <Toaster position="top-right" richColors />
      </body>
    </html>
  );
}
