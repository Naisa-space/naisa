export const MAX_IMAGE_SIZE = 10 * 1024 * 1024
export const IMAGE_TYPES = ['image/jpeg', 'image/png']

export interface PlanImage {
  blob: Blob
  url: string
  width: number
  height: number
}

/** 올릴 수 없는 파일이면 이유를 돌려준다. */
export function imageFileError({ type, size }: Pick<File, 'type' | 'size'>): string | undefined {
  if (type === 'application/pdf')
    return 'PDF는 아직 열 수 없어요. 평면도를 JPG나 PNG로 저장해 올려 주세요.'
  if (!IMAGE_TYPES.includes(type)) return 'JPG나 PNG 이미지만 올릴 수 있어요.'
  if (size > MAX_IMAGE_SIZE) return '이미지가 10MB를 넘어요. 크기를 줄여서 다시 올려 주세요.'
}

/** 손상된 이미지면 예외를 던진다. url은 다 쓴 뒤 URL.revokeObjectURL로 해제한다. */
export async function readImage(blob: Blob): Promise<PlanImage> {
  const url = URL.createObjectURL(blob)
  const image = new Image()
  image.src = url
  try {
    await image.decode()
  } catch (error) {
    URL.revokeObjectURL(url)
    throw error
  }
  return { blob, url, width: image.naturalWidth, height: image.naturalHeight }
}
