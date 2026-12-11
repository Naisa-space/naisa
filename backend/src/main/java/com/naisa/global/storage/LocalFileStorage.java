package com.naisa.global.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 서버 디스크에 파일을 둔다. 컨테이너에서는 {@code naisa.storage.local-dir}에 볼륨을 연결해야 다시 띄워도 남는다. */
@Component
public class LocalFileStorage implements FileStorage {

	private final Path root;

	public LocalFileStorage(@Value("${naisa.storage.local-dir}") String directory) {
		this.root = Path.of(directory).toAbsolutePath().normalize();
	}

	@Override
	public String type() {
		return "LOCAL";
	}

	/** 다 쓴 뒤에 옮겨서, 쓰다 멈춘 파일을 읽지 않게 한다. */
	@Override
	public void write(String key, byte[] content) {
		Path target = resolve(key);
		try {
			Files.createDirectories(target.getParent());
			Path temporary = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
			try {
				Files.write(temporary, content);
				Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
			} finally {
				Files.deleteIfExists(temporary);
			}
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}

	@Override
	public Optional<byte[]> read(String key) {
		try {
			return Optional.of(Files.readAllBytes(resolve(key)));
		} catch (NoSuchFileException exception) {
			return Optional.empty();
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}

	@Override
	public void delete(String key) {
		try {
			Files.deleteIfExists(resolve(key));
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}

	/** 키가 저장 디렉터리 밖을 가리키지 못하게 한다. */
	private Path resolve(String key) {
		Path path = root.resolve(key).normalize();
		if (!path.startsWith(root) || path.equals(root)) {
			throw new IllegalArgumentException("저장 디렉터리 밖의 키입니다: " + key);
		}
		return path;
	}
}
