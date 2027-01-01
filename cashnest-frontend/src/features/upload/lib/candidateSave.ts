import type { UploadSaveItem } from '../types/upload.types';
import type { CandidateItem, CandidateRow, CandidateServerError } from './candidateRows';

export function toSaveBatch(items: CandidateItem[]): { items: UploadSaveItem[]; rows: CandidateRow[] } {
  return { items: [], rows: [] };
}

export function mapSaveErrors(
  details: { field: string; reason: string }[],
  sentRows: CandidateRow[],
): { byRow: Map<number, CandidateServerError[]>; others: string[] } {
  return { byRow: new Map(), others: [] };
}
