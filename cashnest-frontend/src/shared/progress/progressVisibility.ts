/** 진행 바 표시 지연(ms). 이보다 빨리 끝나면 표시하지 않는다. */
export const PROGRESS_SHOW_DELAY_MS = 200;

/** 진행 바 최소 표시 시간(ms). 한번 표시되면 이만큼은 유지한다. */
export const PROGRESS_MIN_VISIBLE_MS = 500;

/** 표시 판정 입력. 시각은 모두 ms 단위 타임스탬프다. */
export interface ProgressVisibilityInput {
  /** 지금 이동 중이거나 요청이 1개 이상인지 */
  active: boolean;
  /** 현재 표시 중인지 */
  visible: boolean;
  /** active가 켜진 시각. 꺼져 있으면 null */
  activeSince: number | null;
  /** 표시를 시작한 시각. 표시 중이 아니면 null */
  visibleSince: number | null;
  now: number;
}

/** 표시 판정 결과. */
export interface ProgressVisibilityResult {
  visible: boolean;
  /** 이만큼(ms) 뒤에 다시 판정해야 한다. 필요 없으면 null */
  waitMs: number | null;
}

/** 지금 표시해야 하는지와 다음 재판정까지 남은 시간을 계산한다. */
export function evaluateProgressVisibility(input: ProgressVisibilityInput): ProgressVisibilityResult {
  const { active, visible, activeSince, visibleSince, now } = input;

  if (active) {
    if (visible) return { visible: true, waitMs: null };
    if (activeSince === null) return { visible: false, waitMs: null };
    const remain = activeSince + PROGRESS_SHOW_DELAY_MS - now;
    return remain <= 0 ? { visible: true, waitMs: null } : { visible: false, waitMs: remain };
  }

  if (!visible) return { visible: false, waitMs: null };
  const remain = (visibleSince ?? now) + PROGRESS_MIN_VISIBLE_MS - now;
  return remain <= 0 ? { visible: false, waitMs: null } : { visible: true, waitMs: remain };
}
