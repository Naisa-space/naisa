package com.naisa.global.storage;

import java.util.Optional;

/**
 * 업로드한 파일의 내용을 두는 곳. 위치(key)는 서버가 만든다.
 * 지금은 서버 디스크({@link LocalFileStorage})만 있고, 클라우드 저장소가 정해지면 구현을 더한다.
 */
public interface FileStorage {

	/** {@code file_asset.storage_type}에 적는 값 */
	String type();

	void write(String key, byte[] content);

	Optional<byte[]> read(String key);

	void delete(String key);
}
