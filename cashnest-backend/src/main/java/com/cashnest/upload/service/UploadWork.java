package com.cashnest.upload.service;

import java.util.function.BooleanSupplier;

/** 뒤에서 실행할 일. AI를 부르기 전마다 active를 확인하고 false면 Stopped를 돌려준다. 트랜잭션 밖에서 불린다. */
@FunctionalInterface
public interface UploadWork {

    UploadResult run(BooleanSupplier active);
}
