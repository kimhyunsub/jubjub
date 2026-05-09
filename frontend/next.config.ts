import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // Docker 운영 배포용 — node_modules 없이 standalone 서버만 가지고 동작.
  output: "standalone",
  images: {
    remotePatterns: [
      // 온비드 물건 사진 — detail_json.potoUrlList[*].urlAdr 에서 내려오는 도메인.
      { protocol: "https", hostname: "www.onbid.co.kr" },
    ],
  },
};

export default nextConfig;
