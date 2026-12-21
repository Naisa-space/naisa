/** 올리기 전에 줄일 긴 변. 서버는 다시 같거나 더 작게 줄이므로 이보다 크게 올릴 필요가 없다. */
export const UPLOAD_SIDE = 1024
const QUALITY = 0.85

/**
 * 휴대폰 사진(보통 3~12MB)을 긴 변 1024px JPEG로 줄인다. 올리는 양이 수십 배 줄고, 브라우저가 사진의
 * 회전 정보(EXIF orientation)를 반영해 그리므로 세로 사진이 눕지 않는다. 새로 그린 JPEG에는 위치 같은 메타데이터가 없다.
 * 줄일 수 없는 브라우저면 원본을 그대로 올리고 서버가 줄인다.
 */
export async function resizeImage(file: Blob, side = UPLOAD_SIDE): Promise<Blob> {
  if (typeof createImageBitmap !== 'function') return file
  let bitmap: ImageBitmap
  try {
    bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' })
  } catch {
    return file
  }
  try {
    const scale = Math.min(1, side / Math.max(bitmap.width, bitmap.height))
    const width = Math.max(1, Math.round(bitmap.width * scale))
    const height = Math.max(1, Math.round(bitmap.height * scale))
    const canvas = document.createElement('canvas')
    canvas.width = width
    canvas.height = height
    const context = canvas.getContext('2d')
    if (!context) return file
    // 투명한 PNG가 검게 되지 않도록 흰 바탕에 그린다.
    context.fillStyle = '#ffffff'
    context.fillRect(0, 0, width, height)
    context.drawImage(bitmap, 0, 0, width, height)
    const blob = await new Promise<Blob | null>((resolve) =>
      canvas.toBlob(resolve, 'image/jpeg', QUALITY),
    )
    return blob && blob.size < file.size ? blob : file
  } finally {
    bitmap.close()
  }
}
