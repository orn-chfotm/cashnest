import { markNavigationStart } from '@/shared/progress/navigationProgress';

/** Next가 라우터 이동(Link, push, replace, 뒤로·앞으로)을 시작할 때 부른다. 진행 바를 켠다. */
export function onRouterTransitionStart() {
  markNavigationStart();
}
