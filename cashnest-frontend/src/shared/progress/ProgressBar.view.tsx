interface ProgressBarViewProps {
  /** 진행 바를 보일지 여부. 지연·최소 표시 시간은 호출 쪽(useProgressVisibility)이 정한다. */
  visible: boolean;
}

/**
 * 전역 진행 바 view(dashboard-loading B안): 3px 트랙 위를 막대가 좌→우로 반복하는 불확정형 바.
 * 요소는 항상 렌더하고 보임 여부만 전환한다. 숨김 상태는 aria-hidden으로 보조기기에서 뺀다.
 * 위치·모양·애니메이션은 globals.css의 progress-bar 블록이 정한다.
 */
export function ProgressBarView({ visible }: ProgressBarViewProps) {
  return (
    <div
      className="progress-bar"
      role="progressbar"
      aria-label="불러오는 중입니다."
      aria-hidden={visible ? undefined : true}
      data-visible={visible ? 'true' : 'false'}
    >
      <i className="progress-bar-thumb" />
    </div>
  );
}
