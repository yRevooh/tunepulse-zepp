import { MessageBuilder } from '../shared/message-side'

const BRIDGE_URL = 'http://127.0.0.1:8080'
const messageBuilder = new MessageBuilder()

function parseJsonBody(body) {
  if (typeof body === 'string') return JSON.parse(body)
  return body
}

async function getBridgeJson(query) {
  const res = await fetch({
    url: BRIDGE_URL + query,
    method: 'GET'
  })
  if (res && res.status >= 400) {
    throw new Error('Bridge HTTP ' + res.status)
  }
  return parseJsonBody(res.body) || {}
}

async function handleRequest(ctx) {
  try {
    const req = messageBuilder.buf2Json(ctx.request.payload)
    const method = req && req.method
    const params = (req && req.params) || {}

    if (method === 'GET_PLAYLISTS') {
      const data = await getBridgeJson('/?playlists=1')
      ctx.response({ data })
      return
    }

    if (method === 'GET_TRACKS') {
      const pid = encodeURIComponent(params.playlistId || '')
      const data = await getBridgeJson('/?tracks=' + pid)
      ctx.response({ data })
      return
    }

    if (method === 'GET_RECOMMENDED') {
      const data = await getBridgeJson('/?recommended=1')
      ctx.response({ data })
      return
    }

    if (method === 'SEARCH') {
      const q = encodeURIComponent(String(params.q || '').trim())
      if (!q) {
        ctx.response({ data: { error: 'Digite algo para buscar' } })
        return
      }
      const data = await getBridgeJson('/?search=' + q)
      ctx.response({ data })
      return
    }

    if (method === 'VOICE_SEARCH') {
      const vData = await getBridgeJson('/?voice=1')
      const q = String((vData && vData.text) || '').trim()
      if (!q) {
        ctx.response({ data: { error: (vData && vData.error) || 'Nao entendi a voz' } })
        return
      }
      const data = await getBridgeJson('/?search=' + encodeURIComponent(q))
      if (data && !data.query) data.query = q
      ctx.response({ data })
      return
    }

    if (method === 'GET_STATE') {
      const data = await getBridgeJson('/?state=1')
      ctx.response({ data })
      return
    }

    if (method === 'GET_QUEUE') {
      const data = await getBridgeJson('/?queue=1')
      ctx.response({ data })
      return
    }

    if (method === 'PLAY_TRACK') {
      const vid = encodeURIComponent(params.videoId || '')
      const lid = encodeURIComponent(params.listId || '')
      const data = await getBridgeJson('/?id=' + vid + '&list=' + lid)
      ctx.response({ data })
      return
    }

    if (method === 'PLAY_LIST') {
      const lid = encodeURIComponent(params.listId || '')
      const data = await getBridgeJson('/?list=' + lid)
      ctx.response({ data })
      return
    }

    if (method === 'MEDIA_CMD') {
      const cmd = encodeURIComponent(params.cmd || '')
      const arg = encodeURIComponent(params.arg !== undefined ? String(params.arg) : '')
      const data = await getBridgeJson('/?cmd=' + cmd + (arg ? '&arg=' + arg : ''))
      ctx.response({ data })
      return
    }

    ctx.response({ data: { error: 'Metodo desconhecido: ' + String(method) } })
  } catch (e) {
    ctx.response({ data: { error: e && e.message ? e.message : String(e) } })
  }
}

AppSideService({
  onInit() {
    messageBuilder.listen(() => {})
    messageBuilder.on('request', (ctx) => {
      handleRequest(ctx)
    })
  },

  onRun() {},

  onDestroy() {}
})
