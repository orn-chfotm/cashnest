/** 진행 중인 api 요청 수 store. 0 아래로 내려가지 않는다. useSyncExternalStore에 쓴다. */

let count = 0;
const listeners = new Set<() => void>();

function emit(): void {
  listeners.forEach((listener) => listener());
}

/** 요청 시작 시 호출한다. */
export function increaseRequest(): void {
  count += 1;
  emit();
}

/** 요청 종료(성공·실패·취소) 시 호출한다. */
export function decreaseRequest(): void {
  count = Math.max(0, count - 1);
  emit();
}

/** 현재 진행 중인 요청 수를 돌려준다. */
export function getCount(): number {
  return count;
}

/** 요청 수가 바뀔 때 부를 listener를 등록하고 해제 함수를 돌려준다. */
export function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}
