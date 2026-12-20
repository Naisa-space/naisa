package com.naisa.domain.furniturescan.domain;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Iterator;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * AI에 보낼 가구 사진. 올린 파일을 그대로 보내지 않고 긴 변 {@value #SIDE}px JPEG로 다시 만든다.
 * <ul>
 *   <li>다시 인코딩하면 EXIF(GPS·기기 정보)를 포함한 메타데이터가 모두 빠진다.</li>
 *   <li>AI 이미지 입력은 작은 해상도(low detail)에서 토큰이 고정이라, 더 큰 사진은 비용만 늘린다.</li>
 *   <li>같은 사진이면 같은 바이트가 나와 해시로 결과를 재사용할 수 있다.</li>
 * </ul>
 * 큰 사진은 머리말로 크기만 먼저 읽고, 필요한 만큼 건너뛰며(subsampling) 풀어 서버 메모리를 아낀다.
 */
public record ScanImage(byte[] jpeg, byte[] sha256, int width, int height) {

	public static final int MAX_BYTES = 10 * 1024 * 1024;
	/** 풀기 전에 거절할 픽셀 수. 작은 파일이 거대한 이미지로 풀리는 압축 폭탄을 막는다. */
	public static final long MAX_PIXELS = 50_000_000L;
	/** AI에 보낼 긴 변 */
	public static final int SIDE = 512;
	private static final float QUALITY = 0.85f;

	private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
	private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

	public static ScanImage normalize(byte[] content) {
		if (content == null || content.length == 0) throw invalid("빈 파일입니다.");
		if (content.length > MAX_BYTES) throw new BusinessException(ErrorCode.FURNITURE_SCAN_TOO_LARGE);
		if (!startsWith(content, PNG) && !startsWith(content, JPEG)) throw invalid("JPG나 PNG 사진만 올릴 수 있습니다.");
		BufferedImage decoded = decode(content);
		BufferedImage resized = fit(decoded);
		byte[] jpeg = encode(resized);
		return new ScanImage(jpeg, sha256(jpeg), resized.getWidth(), resized.getHeight());
	}

	private static BufferedImage decode(byte[] content) {
		// ImageIO.createImageInputStream은 설정에 따라 임시 파일 캐시를 쓴다. 원본(EXIF 포함)이 디스크에 닿지 않게 메모리 캐시를 직접 만든다.
		try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) throw invalid("사진을 읽을 수 없습니다.");
			ImageReader reader = readers.next();
			try {
				reader.setInput(input, true, true);
				int width = reader.getWidth(0);
				int height = reader.getHeight(0);
				if (width < 1 || height < 1 || (long) width * height > MAX_PIXELS) {
					throw invalid("사진이 너무 큽니다. 5,000만 화소 이하로 올려 주세요.");
				}
				// 목표의 두 배보다 크면 정수배로 건너뛰며 읽고, 나머지는 보간으로 줄인다.
				int step = Math.max(1, Math.max(width, height) / (SIDE * 2));
				ImageReadParam param = reader.getDefaultReadParam();
				param.setSourceSubsampling(step, step, 0, 0);
				BufferedImage image = reader.read(0, param);
				if (image == null) throw invalid("사진을 읽을 수 없습니다.");
				return image;
			} finally {
				reader.dispose();
			}
		} catch (IOException | RuntimeException exception) {
			if (exception instanceof BusinessException business) throw business;
			throw invalid("사진이 손상되었습니다. 다시 저장해 올려 주세요.");
		}
	}

	/** 긴 변을 {@value #SIDE}px로 줄인다. 투명한 PNG는 흰 바탕에 놓는다. 이미 작으면 크기는 그대로 둔다. */
	private static BufferedImage fit(BufferedImage source) {
		double scale = Math.min(1.0, (double) SIDE / Math.max(source.getWidth(), source.getHeight()));
		int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
		int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
		BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = target.createGraphics();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			graphics.setColor(Color.WHITE);
			graphics.fillRect(0, 0, width, height);
			graphics.drawImage(source, 0, 0, width, height, null);
		} finally {
			graphics.dispose();
		}
		return target;
	}

	/** 메타데이터 없이 JPEG로 쓴다. */
	private static byte[] encode(BufferedImage image) {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (MemoryCacheImageOutputStream output = new MemoryCacheImageOutputStream(bytes)) {
			writer.setOutput(output);
			ImageWriteParam param = writer.getDefaultWriteParam();
			param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			param.setCompressionQuality(QUALITY);
			writer.write(null, new IIOImage(image, null, null), param);
		} catch (IOException exception) {
			throw new IllegalStateException("사진을 JPEG로 만들지 못했습니다.", exception);
		} finally {
			writer.dispose();
		}
		return bytes.toByteArray();
	}

	private static byte[] sha256(byte[] content) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(content);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static boolean startsWith(byte[] content, byte[] prefix) {
		return content.length >= prefix.length && Arrays.equals(content, 0, prefix.length, prefix, 0, prefix.length);
	}

	private static BusinessException invalid(String message) {
		return new BusinessException(ErrorCode.FURNITURE_SCAN_INVALID_IMAGE, message);
	}
}
