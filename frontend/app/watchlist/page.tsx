import type { Metadata } from "next";
import WatchlistContent from "./WatchlistContent";

export const metadata: Metadata = {
  title: "즐겨찾기",
  description: "이 브라우저에 저장한 관심 공매 물건 목록",
  robots: { index: false, follow: false },
};

export default function WatchlistPage() {
  return <WatchlistContent />;
}
