package com.cashnest.upload.service;

import com.cashnest.upload.dto.UploadResponse;
import org.springframework.stereotype.Service;

/** 올린 파일을 읽어 접수 내용을 만들고 접수한다. 뒤에서 할 추출과 중복 확인을 여기서 잇는다. */
@Service
public class UploadReceiver {

    /**
     * 파일을 읽고 접수한다. 원본 바이트는 뒤에서 실행할 일에 넘기지 않는다. 트랜잭션 밖에서 불러야 한다.
     */
    public UploadResponse receive(Long userId, String fileName, byte[] content) {
        // 최소 골격. 구현 전이다
        throw new UnsupportedOperationException("upload receive is not implemented");
    }
}
