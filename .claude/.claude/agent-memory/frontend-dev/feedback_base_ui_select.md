---
name: @base-ui/react Select onValueChange 타입 주의
description: @base-ui/react의 Select.Root onValueChange 시그니처가 string | null을 전달함 — string만 받으면 TS 에러
type: feedback
---

`@base-ui/react`의 `Select.Root`의 `onValueChange` 콜백 시그니처:
```ts
onValueChange?: (value: Value | null, eventDetails: SelectRootChangeEventDetails) => void
```

핸들러를 `(value: string) => void`로 정의하면 TS2322 에러 발생.

**Why:** base-ui Select는 선택 해제 시 null을 전달할 수 있음. shadcn/ui의 Radix 기반 Select와 다름.

**How to apply:** Select의 onValueChange 핸들러는 항상 `(value: string | null) => void`로 정의할 것. null 케이스를 명시적으로 처리 (early return 또는 null coalescing).

## 수정 패턴
```ts
// 잘못된 예
const handleChange = (value: string) => { ... }

// 올바른 예
const handleChange = (value: string | null) => {
  if (value === null) return;
  // ...
}
```
