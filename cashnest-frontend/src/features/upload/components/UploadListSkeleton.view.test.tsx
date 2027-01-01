import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { UploadListSkeletonView } from './UploadListSkeleton.view';

afterEach(cleanup);

describe('UploadListSkeletonView', () => {
  it('불러오는 중임을 한 번 알리고 블록은 보조기기에서 숨긴다', () => {
    const { container } = render(<UploadListSkeletonView />);

    expect(screen.getAllByRole('status')).toHaveLength(1);
    expect(screen.getAllByText('불러오는 중입니다.')).toHaveLength(1);
    expect(screen.getByText('불러오는 중입니다.').closest('[aria-hidden="true"]')).toBeNull();
    expect(container.querySelector('[aria-hidden="true"]')).not.toBeNull();
  });
});
