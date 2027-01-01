'use client';

import type { CandidateValidator } from '../lib/candidateRows';
import type { Candidate, Upload, UploadCategoryOption } from '../types/upload.types';

export interface UploadReviewProps {
  upload: Upload;
  candidates: Candidate[];
  categories: UploadCategoryOption[];
  validate: CandidateValidator;
}

export function UploadReviewView(props: UploadReviewProps) {
  return null;
}
