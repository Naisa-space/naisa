package com.naisa.domain.floorplan.domain;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 올린 평면도 이미지의 형식과 크기. 확장자나 Content-Type이 아니라 파일 내용으로 판단한다.
 * 이미지를 통째로 풀지 않고 머리말만 읽어, 큰 이미지로 서버 메모리를 채우지 못하게 한다.
 */
public record PlanImageFile(String mimeType, String extension, int width, int height) {

	public static final int MAX_BYTES = 10 * 1024 * 1024;
	/** 한 변의 최대 픽셀 수 */
	public static final int MAX_SIDE = 10_000;

	private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
	private static final byte[] PNG_END = {'I', 'E', 'N', 'D'};
	private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
	private static final byte[] JPEG_END = {(byte) 0xFF, (byte) 0xD9};
	/** 끝 표시를 찾을 범위. 끝 표시 뒤에 붙은 메타데이터를 허용한다. */
	private static final int END_WINDOW = 64 * 1024;

	public static PlanImageFile inspect(byte[] content) {
		if (content.length == 0) {
			throw invalid("빈 파일입니다.");
		}
		if (content.length > MAX_BYTES) {
			throw new BusinessException(ErrorCode.FLOOR_PLAN_IMAGE_TOO_LARGE);
		}
		boolean png = startsWith(content, PNG);
		boolean jpeg = !png && startsWith(content, JPEG);
		if (!png && !jpeg) {
			throw invalid("JPG나 PNG 이미지만 올릴 수 있습니다.");
		}
		// 내려받다 끊긴 파일처럼 끝이 잘린 이미지를 막는다.
		if (!endsNear(content, png ? PNG_END : JPEG_END)) {
			throw invalid("이미지가 손상되었습니다. 파일을 다시 저장해 올려 주세요.");
		}
		int[] size = readSize(content);
		if (size[0] < 1 || size[1] < 1 || size[0] > MAX_SIDE || size[1] > MAX_SIDE) {
			throw invalid("이미지의 가로·세로는 " + MAX_SIDE + "픽셀 이하여야 합니다.");
		}
		return png
			? new PlanImageFile("image/png", "png", size[0], size[1])
			: new PlanImageFile("image/jpeg", "jpg", size[0], size[1]);
	}

	private static int[] readSize(byte[] content) {
		try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) {
				throw invalid("이미지를 읽을 수 없습니다.");
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(input, true, true);
				return new int[] {reader.getWidth(0), reader.getHeight(0)};
			} finally {
				reader.dispose();
			}
		} catch (IOException | RuntimeException exception) {
			if (exception instanceof BusinessException business) {
				throw business;
			}
			throw invalid("이미지가 손상되었습니다. 파일을 다시 저장해 올려 주세요.");
		}
	}

	private static boolean startsWith(byte[] content, byte[] prefix) {
		return content.length >= prefix.length && Arrays.equals(content, 0, prefix.length, prefix, 0, prefix.length);
	}

	private static boolean endsNear(byte[] content, byte[] marker) {
		for (int index = content.length - marker.length; index >= Math.max(0, content.length - END_WINDOW); index--) {
			if (Arrays.equals(content, index, index + marker.length, marker, 0, marker.length)) {
				return true;
			}
		}
		return false;
	}

	private static BusinessException invalid(String message) {
		return new BusinessException(ErrorCode.FLOOR_PLAN_IMAGE_INVALID, message);
	}
}
