import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { UploadReviewSkeletonView } from './UploadReviewSkeleton.view';

afterEach(cleanup);

describe('UploadReviewSkeletonView', () => {
  it('has one status with the loading text and hides the blocks', () => {
    const { container } = render(<UploadReviewSkeletonView />);

    expect(screen.getAllByRole('status')).toHaveLength(1);
    expect(screen.getByText('불러오는 중입니다.')).toBeTruthy();
    expect(container.querySelector('[aria-hidden]')).toBeTruthy();
  });
});
