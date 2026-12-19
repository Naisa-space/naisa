export interface ServerSentEvent {
  event: string
  data: string
}

export function createSseParser(onEvent: (event: ServerSentEvent) => void) {
  let buffer = ''

  function dispatch(block: string) {
    let event = 'message'
    const data: string[] = []
    for (const line of block.split(/\r?\n/)) {
      if (line.startsWith('event:')) event = line.slice(6).trimStart()
      else if (line.startsWith('data:')) data.push(line.slice(5).trimStart())
    }
    if (data.length) onEvent({ event, data: data.join('\n') })
  }

  return {
    push(chunk: string) {
      buffer += chunk
      let separator = buffer.search(/\r?\n\r?\n/)
      while (separator >= 0) {
        const block = buffer.slice(0, separator)
        const matched = buffer.slice(separator).match(/^\r?\n\r?\n/)
        buffer = buffer.slice(separator + (matched?.[0].length ?? 2))
        dispatch(block)
        separator = buffer.search(/\r?\n\r?\n/)
      }
    },
    finish() {
      if (buffer.trim()) dispatch(buffer)
      buffer = ''
    },
  }
}
