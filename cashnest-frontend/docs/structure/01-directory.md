# 디렉터리 구조

> 예시의 도메인·화면은 설명용이다. `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [이름 규칙](02-naming.md) · [서버·클라이언트 컴포넌트](../component/01-server-client.md)

## 용어
| 용어 | 뜻 |
|---|---|
| App Router | `src/app/`의 폴더 구조가 URL이 되는 Next.js 방식 |
| route group `(이름)` | 디스크에는 있는 폴더지만 **URL에서는 빠지는** 폴더 |
| private folder `_이름` | URL이 되지 않는 폴더 |

## 핵심 규칙
1. `app/`은 주소와 조립만, 도메인 코드는 `features/<domain>/`, 공통 코드는 `shared/`에 둔다.
2. 의존 방향은 `app → features → shared`다.
3. 도메인끼리는 직접 import하지 않고 `app/`에서 조립한다. 예외: 다른 도메인은 `features/category`의 `CategoryPickerView`·`CategoryIconView`만 import한다(한 방향).
4. URL을 바꾸지 않고 화면을 묶을 때 `()`를 쓴다.
5. `page.tsx`는 조립만 한다.
6. 값 하나만 다른 같은 화면은 정적 경로 파일 여러 개가 같은 view에 그 값을 넘긴다.

---

## 규칙 1. 세 영역으로 나눈다

✅ 올바른 예
```
cashnest-frontend/src/
├─ app/                              # 주소
│  ├─ (auth)/login/page.tsx          # /login
│  ├─ (main)/layout.tsx              # 메뉴가 있는 공통 레이아웃
│  ├─ (main)/calendar/page.tsx       # /calendar 캘린더 (/는 현재 next.config.ts redirects로 /calendar에 307)
│  ├─ (main)/ledgers/
│  │  ├─ page.tsx                    # /ledgers 거래 검색
│  │  ├─ loading.tsx
│  │  └─ error.tsx
│  └─ layout.tsx
├─ features/                         # 도메인 (BE 패키지 이름과 맞춘다)
│  └─ ledger/
│     ├─ api/                        # BE 호출 함수
│     ├─ components/                 # view
│     ├─ hooks/                      # 상태·이벤트 로직
│     ├─ schemas/                    # 입력 검증
│     ├─ lib/                        # 상태가 없는 함수
│     └─ types/
├─ shared/                           # 여러 도메인이 함께 쓰는 것
│  ├─ api/                           # API 클라이언트, 응답 타입, HTTP 상태 상수, 오류 처리
│  ├─ hooks/                         # useRequest 등 공통 훅
│  ├─ progress/                      # 전역 진행 바 상태(요청 수, 이동 중, 표시 판정)
│  ├─ lib/
│  └─ ui/                            # shadcn/ui 컴포넌트
├─ instrumentation-client.ts         # 이동 시작 감지(onRouterTransitionStart)
└─ proxy.ts                          # 화면 요청 전처리 (app/과 같은 위치)
```

도메인 안의 하위 폴더는 필요한 것만 만든다.

❌ 금지 예
```
// ❌ 도메인 코드가 app에 섞임: 다른 화면에서 재사용할 위치가 애매해진다
src/app/ledgers/
├─ page.tsx
├─ LedgerList.tsx
└─ ledgerApi.ts
```

## 규칙 2. 의존은 한 방향이다

✅ 올바른 예
```ts
// features/ledger/components/LedgerList.view.tsx
import { Button } from '@/shared/ui/button';
```

❌ 금지 예
```ts
// ❌ shared가 도메인을 안다: 공통 코드가 특정 도메인에 묶인다
// shared/lib/format.ts
import type { LedgerType } from '@/features/ledger/types/ledger.types';
```

## 규칙 3. 도메인끼리는 app에서 조립한다

거래 폼에 카테고리 목록이 필요하면 `page.tsx`가 가져와 props로 넘긴다. 거래 쪽은 필요한 모양만 자기 타입으로 선언한다.

✅ 올바른 예
```tsx
// app/(main)/calendar/page.tsx
export default async function CalendarPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const query = parseCalendarQuery(await searchParams); // month, date
  const [calendar, categories] = await Promise.all([
    getLedgerCalendar(query), // features/ledger
    getCategories(), // features/category
  ]);
  if (!calendar.ok) {
    return <p>{calendar.error.message}</p>;
  }
  if (!categories.ok) {
    return <p>{categories.error.message}</p>;
  }
  // 입력·수정 팝업 폼은 LedgerCalendarView 안에서 연다
  return <LedgerCalendarView query={query} calendar={calendar.data} categories={categories.data} />; // features/ledger
}
```

```ts
// features/ledger/types/ledger.types.ts
export interface CategoryOption {
  id: number;
  name: string;
  color: string;
  icon: string;
  type: LedgerType;
}
```

❌ 금지 예
```tsx
// ❌ 거래 도메인이 카테고리 도메인을 직접 import
// features/ledger/components/LedgerForm.view.tsx
import { getCategories } from '@/features/category/api/category.server.api';
```

### 예외: 카테고리 선택 단계와 아이콘 표시

거래 입력 팝업 폼은 팝업 안에서 카테고리 선택 단계를 열고, 고른 카테고리를 콜백으로 돌려받는다. 서버 컴포넌트인 `page.tsx`는 함수를 넘길 수 없어 `app/`에서 조립할 수 없다. 카테고리 아이콘(아이콘 코드 → lucide 아이콘, HEX 색)은 거래 목록·통계 차트도 그린다. 그래서 다른 도메인은 `features/category/components`의 두 컴포넌트만 import한다.
- `CategoryPickerView`(거래 팝업 안에 들어가는 단계 화면): 탭 유형의 내 카테고리를 아이콘 목록으로 보여 주고 고르기·새 카테고리 등록만 한다. 열릴 때 `GET /api/categories?type=`으로 목록을 받는다(브라우저 조회, useRequest). 등록하면 그 카테고리를 `onSelect`로 돌려준다.
- `CategoryIconView`: color(HEX)·icon 코드를 받아 아이콘을 그린다. 배경은 color, 아이콘 색은 배경과의 대비로 정한다([UI 규칙 3 예외](../component/03-ui.md)). 팔레트(`CATEGORY_PALETTE`), 아이콘 대응표(`CATEGORY_ICONS`), 대비색 함수(`getIconColorOn`)는 `features/category/lib`에 둔다. 카테고리 아이콘 표시는 이 컴포넌트 한 곳에서만 한다.
카테고리 API 호출과 관리 화면은 모두 `features/category` 안에 둔다. 반대 방향(`category` → 다른 도메인) import는 금지한다. 유형 타입은 `features/category/types`의 `CategoryType = 'INCOME' | 'EXPENSE'`를 쓰거나 같은 모양을 자기 타입으로 선언한다.

✅ 올바른 예
```tsx
// features/ledger/components/LedgerForm.view.tsx
import { CategoryPickerView } from '@/features/category/components/CategoryPicker.view';
import { CategoryIconView } from '@/features/category/components/CategoryIcon.view';
```

```tsx
// features/category/components/CategoryPicker.view.tsx
export function CategoryPickerView({ type, selectedId, onSelect, onClose }: CategoryPickerProps) {
  // 열릴 때 GET /api/categories?type=. 등록(POST) 성공 시 onSelect(created) (API 계약 §4)
}
```

❌ 금지 예
```tsx
// ❌ 다른 도메인이 카테고리 API를 직접 호출: 두 컴포넌트 밖의 import는 예외가 아니다
import { getCategories } from '@/features/category/api/category.api';
```

```tsx
// ❌ 선택 단계에서 수정·삭제: 수정·삭제는 설정의 관리 화면에서만 한다
<CategoryPickerView type="EXPENSE" onEdit={...} onDelete={...} />
```

## 규칙 4. `()`는 URL을 바꾸지 않고 묶는다

`(auth)` 폴더는 **실제로 존재**한다. URL에만 나타나지 않는다. 서로 다른 레이아웃을 적용하거나 관련 화면을 묶을 때 쓴다. 두 그룹에 같은 URL이 되는 화면을 만들지 않는다.

✅ 올바른 예
```
app/(auth)/login/page.tsx        →  /login          메뉴 없는 레이아웃
app/(main)/ledgers/page.tsx →  /ledgers   메뉴 있는 레이아웃
```

❌ 금지 예
```
// ❌ 두 파일 모두 /settings가 되어 충돌한다
app/(auth)/settings/page.tsx
app/(main)/settings/page.tsx
```

로그인 후 첫 화면은 캘린더 `/calendar`(`(main)/calendar/page.tsx`)다. 로그인·회원가입 성공 뒤와 앱 안의 링크는 `/calendar`를 직접 가리킨다. `/`에는 현재 page를 두지 않고(`app/page.tsx`, `(main)/page.tsx` 모두 없음) `next.config.ts`의 `redirects()`에서 `{ source: '/', destination: '/calendar', permanent: false }`로 임시(307) 리다이렉트한다. 쿼리(`month`·`date`)는 그대로 넘어간다. 나중에 `/`에 다른 페이지를 둘 수 있으므로 영구 리다이렉트(308)는 쓰지 않는다(브라우저가 캐시해 되돌리기 어렵다). `/`에 page를 추가하면 이 redirect를 함께 지운다. redirects는 `proxy.ts`보다 먼저 실행되므로 로그인 쿠키가 없으면 `/` → `/calendar` → `/login` 순서로 이동한다.

## 규칙 5. page.tsx는 조립만 한다

`page.tsx`는 URL 값(`params`, `searchParams`)을 읽어 도메인 컴포넌트에 넘긴다. 최신 Next.js에서 두 값은 `Promise`이므로 `await`한다.

✅ 올바른 예
```tsx
// app/(main)/ledgers/page.tsx
export default async function LedgersPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const condition = parseLedgerSearch(await searchParams);

  return (
    <>
      <LedgerFilterView condition={condition} />
      <LedgerListView condition={condition} />
    </>
  );
}
```

❌ 금지 예
```tsx
// ❌ page에 조회, 화면, 이벤트를 모두 작성
'use client';

export default function LedgersPage() {
  const [items, setItems] = useState([]);
  useEffect(() => {
    fetch('/api/ledgers').then(/* ... */);
  }, []);
  return <table>{/* ... */}</table>;
}
```

## 규칙 6. 값 하나만 다른 같은 화면은 정적 경로가 값을 넘긴다

설정의 수입·지출 카테고리 관리처럼 유형만 다른 화면은 view 하나를 만들고, 경로마다 `page.tsx`가 그 값을 넘긴다. 동적 경로(`[type]`)로 받으면 URL 값 검증과 잘못된 값의 not-found 처리가 따로 필요하다.

✅ 올바른 예
```
app/(main)/settings/categories/expense/page.tsx  →  /settings/categories/expense
app/(main)/settings/categories/income/page.tsx   →  /settings/categories/income
```

```tsx
// app/(main)/settings/categories/expense/page.tsx
export default async function ExpenseCategoriesPage() {
  const result = await getCategories('EXPENSE'); // features/category
  if (!result.ok) {
    return <p>{result.error.message}</p>;
  }
  return <CategoryManageView type="EXPENSE" categories={result.data} />;
}
```

`CategoryManageView`(features/category)는 추가·수정·삭제 뒤 `router.refresh()`로 목록을 다시 그린다([서버 조회 규칙 5](../data/01-server-fetch.md)). 이름·색상·아이콘 입력은 선택 단계의 등록과 같은 `CategoryEditorView`를 쓴다.

❌ 금지 예
```
// ❌ 유형마다 view를 복사: 한쪽만 고치면 두 화면이 달라진다
features/category/components/IncomeCategoryManage.view.tsx
features/category/components/ExpenseCategoryManage.view.tsx
```
