import axios from 'axios'
import { describe, expect, it } from 'vitest'

import { toApiClientError } from './error'

describe('toApiClientError', () => {
  it('keeps common API errors typed and distinguishable from network failures', () => {
    const response = {
      status: 401,
      data: { success: false, error: { code: 'COMMON_401', message: 'unauthorized' } },
      headers: {},
      statusText: 'Unauthorized',
      config: { headers: new axios.AxiosHeaders() },
    }
    const rejected = new axios.AxiosError('unauthorized', undefined, response.config, undefined, response)

    expect(toApiClientError(rejected)).toMatchObject({ code: 'COMMON_401', status: 401 })
    expect(toApiClientError(new axios.AxiosError('timeout', 'ETIMEDOUT'))).toMatchObject({
      code: 'NETWORK_TIMEOUT',
      status: undefined,
    })
  })
})
