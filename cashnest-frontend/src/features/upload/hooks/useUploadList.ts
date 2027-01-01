'use client';

import { useCallback, useEffect, useRef, useState } from 'react';
import { useRequest } from '@/shared/hooks/useRequest';
import { cancelUpload, discardUpload, fetchAiUsages, fetchUploads } from '../api/upload.api';
import { errorCodeOf, handleSilentError } from '../lib/uploadErrors';
import { isActiveUpload } from '../lib/uploadListFormat';
import type { AiUsage, Upload, UploadRequestOptions } from '../types/upload.types';

const POLL_INTERVAL_MS = 5000;

/**
 * 업로드 목록과 남은 횟수. 첫 값은 서버가 조회해 넘기고 이후 갱신은 이 훅이 한다.
 * 진행 중인 업로드가 있고 화면이 보일 때만 앞 응답을 받은 5초 뒤에 다시 묻는다.
 */
export function useUploadList(initialUploads: Upload[], initialUsages: AiUsage[]) {
  const [uploads, setUploads] = useState(initialUploads);
  const [usages, setUsages] = useState(initialUsages);
  const uploadsRef = useRef(initialUploads);
  // 화면에서 목록을 바꿀 때마다 늘린다. 그 전에 보낸 조회의 늦은 응답은 버린다
  const version = useRef(0);
  const { run, isPending } = useRequest();
  const hasActive = uploads.some(isActiveUpload);

  /** 남은 횟수를 다시 조회한다. 실패하면 앞 값을 두고 null을 돌려준다. */
  const refreshUsages = useCallback(async (options?: UploadRequestOptions): Promise<AiUsage[] | null> => {
    try {
      const next = await fetchAiUsages(options);
      setUsages(next);
      return next;
    } catch (error) {
      handleSilentError(error);
      return null;
    }
  }, []);

  // 목록을 바꾼다. 진행 중이던 업로드가 끝났거나 사라졌으면 남은 횟수도 다시 조회한다
  const commit = useCallback(
    (next: Upload[], options?: UploadRequestOptions) => {
      const stillActive = new Set(next.filter(isActiveUpload).map((upload) => upload.id));
      const finished = uploadsRef.current.some((upload) => isActiveUpload(upload) && !stillActive.has(upload.id));
      uploadsRef.current = next;
      setUploads(next);
      if (finished) {
        void refreshUsages(options);
      }
    },
    [refreshUsages],
  );

  const change = (next: Upload[]) => {
    version.current += 1;
    commit(next);
  };

  /** 사용자의 요청에 이어 목록을 다시 불러온다. */
  const reload = async () => {
    const next = await fetchUploads();
    change(next);
  };

  /** 접수한 업로드를 맨 앞에 더하고 남은 횟수를 다시 조회한다. */
  const addUpload = (upload: Upload) => {
    change([upload, ...uploadsRef.current.filter((item) => item.id !== upload.id)]);
    void refreshUsages();
  };

  const remove = (id: number) => change(uploadsRef.current.filter((upload) => upload.id !== id));

  useEffect(() => {
    if (!hasActive) {
      return;
    }
    let controller: AbortController | undefined;
    let timer: number | undefined;

    const stop = () => {
      window.clearTimeout(timer);
      controller?.abort();
    };
    const poll = async () => {
      const current = new AbortController();
      controller = current;
      const sentVersion = version.current;
      try {
        const next = await fetchUploads({ signal: current.signal, _background: true });
        if (!current.signal.aborted && sentVersion === version.current) {
          commit(next, { _background: true });
        }
      } catch (error) {
        if (!current.signal.aborted) {
          handleSilentError(error);
        }
      }
      if (!current.signal.aborted) {
        timer = window.setTimeout(poll, POLL_INTERVAL_MS);
      }
    };
    const onVisibilityChange = () => {
      stop();
      if (document.visibilityState === 'visible') {
        void poll();
      }
    };

    if (document.visibilityState === 'visible') {
      timer = window.setTimeout(poll, POLL_INTERVAL_MS);
    }
    document.addEventListener('visibilitychange', onVisibilityChange);
    return () => {
      document.removeEventListener('visibilitychange', onVisibilityChange);
      stop();
    };
  }, [hasActive, commit]);

  // 이미 지워진 업로드(만료, 다른 탭)면 목록을 맞춘 뒤 공통 처리로 알린다
  const reloadIfGone = async (error: unknown) => {
    if (errorCodeOf(error) === 'UPLOAD_NOT_FOUND') {
      await reload().catch(handleSilentError);
    }
    throw error;
  };

  const onCancel = (id: number) =>
    run(async () => {
      try {
        await cancelUpload(id);
      } catch (error) {
        if (errorCodeOf(error) === 'UPLOAD_ALREADY_FINISHED') {
          await reload(); // 끝난 결과를 보인다
          return;
        }
        await reloadIfGone(error);
      }
      remove(id);
    });

  const onDiscard = (id: number) =>
    run(async () => {
      try {
        await discardUpload(id);
      } catch (error) {
        await reloadIfGone(error);
      }
      remove(id);
    });

  return {
    uploads,
    usage: usages.find((item) => item.feature === 'UPLOAD_SCAN'),
    isPending,
    onCancel,
    onDiscard,
    addUpload,
    reload,
    refreshUsages,
  };
}
