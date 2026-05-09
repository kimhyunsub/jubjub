"use client";

/**
 * RootLayout 자체가 던지는 예외를 잡는 최상위 바운더리.
 * html/body 태그를 직접 렌더해야 한다 (layout.tsx 가 이미 깨진 상태이므로).
 */
interface Props {
  error: Error & { digest?: string };
  reset: () => void;
}

export default function GlobalError({ error, reset }: Props) {
  return (
    <html lang="ko">
      <body
        style={{
          display: "flex",
          minHeight: "100vh",
          alignItems: "center",
          justifyContent: "center",
          padding: "1rem",
          fontFamily: "system-ui, sans-serif",
          backgroundColor: "#f9fafb",
          color: "#111827",
          margin: 0,
        }}
      >
        <div style={{ textAlign: "center", maxWidth: "28rem" }}>
          <h1 style={{ fontSize: "1.125rem", fontWeight: 600 }}>
            서비스에 접속할 수 없습니다
          </h1>
          <p style={{ marginTop: "0.5rem", color: "#6b7280", fontSize: "0.875rem" }}>
            잠시 후 다시 시도해 주세요.
          </p>
          {error.digest && (
            <p
              style={{
                marginTop: "0.75rem",
                fontSize: "0.75rem",
                color: "#9ca3af",
                fontFamily: "monospace",
              }}
            >
              ref: {error.digest}
            </p>
          )}
          <button
            type="button"
            onClick={reset}
            style={{
              marginTop: "1.5rem",
              padding: "0.5rem 1rem",
              backgroundColor: "#111827",
              color: "white",
              borderRadius: "0.375rem",
              border: 0,
              fontSize: "0.875rem",
              cursor: "pointer",
            }}
          >
            다시 시도
          </button>
        </div>
      </body>
    </html>
  );
}
