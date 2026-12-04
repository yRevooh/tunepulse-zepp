import { createWidget, deleteWidget, widget, align, prop } from '@zos/ui'

const APP_ID = 1094822
let ble = null
let bleReady = false
let sidePort = 0
let traceSeq = 10001
let shakeTimer = null
let shakeQ = []
let reqMap = {}
let sessMap = {}

let uiW = []
let bodyW = []
let playerBuilt = false
let cardBgW = null
let cardBarW = null
let titleW = null
let artistW = null
let barFillW = null
let timeTextW = null
let seekBackW = null
let seekFwdW = null
let volW = null
let playBtnW = null
let likeBtnW = null
let qW = null
let lastBarW = -1
let lastAccent = -1
let lastBg = -1
let posBase = 0
let posBaseAt = 0
let tickTimer = null
let syncTimer = null
let stateBusy = false

let viewMode = 'player'
let activeTab = 'pl'
let queryText = ''
let plCache = null
let recCache = null
let tracksCache = {}
let lang = 'en'

const STR = {
  pt: {
    ready: 'Pronto',
    tapLib: 'Toque em Biblioteca',
    queue: 'Fila',
    lib: 'Biblioteca / Busca',
    player: '< Player',
    refresh: 'Atualizar',
    playlists: 'Playlists',
    mix: 'Mix',
    search: 'Buscar',
    openPlayer: 'Abrir Player',
    reload: 'Recarregar',
    loading: 'Carregando...',
    loadPl: 'Carregando playlists...',
    noPl: 'Sem playlists',
    loadMix: 'Gerando mix...',
    noMix: 'Sem recomendacoes',
    refreshMix: 'Atualizar Mix',
    loadTr: 'Carregando faixas...',
    back: '< Voltar',
    playAll: 'Tocar Tudo',
    newSearch: '< Nova Busca',
    voiceBtn: 'Pesquisar por Voz',
    voiceShort: 'Falar (Voz)',
    speak: 'Fale perto do celular...',
    searching: 'Buscando ',
    noRes: 'Nada encontrado',
    typeHint: 'Digite abaixo...',
    del: 'Apagar',
    space: 'Espaco',
    emptyQ: 'Fila vazia',
    loadQ: 'Carregando fila...',
    btOff: 'Conecte o Bluetooth',
    timeout: 'Abra TunePulse no celular',
    noZepp: 'Abra Zepp + TunePulse',
    liked: 'Musicas Curtidas'
  },
  en: {
    ready: 'Ready',
    tapLib: 'Tap Library',
    queue: 'Queue',
    lib: 'Library / Search',
    player: '< Player',
    refresh: 'Refresh',
    playlists: 'Playlists',
    mix: 'Mix',
    search: 'Search',
    openPlayer: 'Open Player',
    reload: 'Reload',
    loading: 'Loading...',
    loadPl: 'Loading playlists...',
    noPl: 'No playlists',
    loadMix: 'Loading mix...',
    noMix: 'No recommendations',
    refreshMix: 'Refresh Mix',
    loadTr: 'Loading tracks...',
    back: '< Back',
    playAll: 'Play All',
    newSearch: '< New Search',
    voiceBtn: 'Voice Search',
    voiceShort: 'Voice',
    speak: 'Speak near phone...',
    searching: 'Searching ',
    noRes: 'No results',
    typeHint: 'Type below...',
    del: 'Del',
    space: 'Space',
    emptyQ: 'Queue is empty',
    loadQ: 'Loading queue...',
    btOff: 'Connect Bluetooth',
    timeout: 'Open TunePulse on phone',
    noZepp: 'Open Zepp + TunePulse',
    liked: 'Liked Music'
  },
  es: {
    ready: 'Listo',
    tapLib: 'Toca Biblioteca',
    queue: 'Cola',
    lib: 'Biblioteca / Buscar',
    player: '< Player',
    refresh: 'Actualizar',
    playlists: 'Playlists',
    mix: 'Mix',
    search: 'Buscar',
    openPlayer: 'Abrir Player',
    reload: 'Recargar',
    loading: 'Cargando...',
    loadPl: 'Cargando playlists...',
    noPl: 'Sin playlists',
    loadMix: 'Cargando mix...',
    noMix: 'Sin recomendaciones',
    refreshMix: 'Actualizar Mix',
    loadTr: 'Cargando canciones...',
    back: '< Volver',
    playAll: 'Reproducir',
    newSearch: '< Nueva Busq.',
    voiceBtn: 'Buscar por Voz',
    voiceShort: 'Voz',
    speak: 'Habla cerca del cel...',
    searching: 'Buscando ',
    noRes: 'Sin resultados',
    typeHint: 'Escribe abajo...',
    del: 'Borrar',
    space: 'Espacio',
    emptyQ: 'Cola vacia',
    loadQ: 'Cargando cola...',
    btOff: 'Conecta el Bluetooth',
    timeout: 'Abre TunePulse en el cel',
    noZepp: 'Abre Zepp + TunePulse',
    liked: 'Me Gusta'
  }
}

function trText(k) {
  const d = STR[lang] || STR.en
  return d[k] || STR.en[k] || k
}

function initLang() {
  try {
    const s = __$$R$$__('@zos/settings')
    if (s && typeof s.getLanguage === 'function') {
      const code = s.getLanguage()
      if (code === 15 || code === 20) lang = 'pt'
      else if (code === 3) lang = 'es'
      else lang = 'en'
    }
  } catch (e) {}
}

let st = {
  title: 'TunePulse',
  artist: '',
  playing: false,
  pos: 0,
  dur: 0,
  vol: 50,
  accent: 0xff2a5f,
  bg: 0x14121d,
  liked: false
}

function fmtTime(sec) {
  const s = Math.max(0, Math.floor(sec || 0))
  const m = Math.floor(s / 60)
  const r = s % 60
  return (m < 10 ? '0' : '') + m + ':' + (r < 10 ? '0' : '') + r
}

function makeBin(type, p2, pBuf) {
  const b = Buffer.alloc(16 + pBuf.byteLength)
  b.writeUInt8(1, 0)
  b.writeUInt8(1, 1)
  b.writeUInt16LE(type, 2)
  b.writeUInt16LE(20, 4)
  b.writeUInt16LE(p2, 6)
  b.writeUInt32LE(APP_ID, 8)
  b.writeUInt32LE(0, 12)
  b.fill(pBuf, 16, 16 + pBuf.byteLength)
  return b
}

function makePayload(tid, obj) {
  const d = Buffer.from(JSON.stringify(obj), 'utf-8')
  const b = Buffer.alloc(66 + d.byteLength)
  b.writeUInt32LE(tid, 0)
  b.writeUInt32LE(0, 4)
  b.writeUInt32LE(1001, 8)
  b.writeUInt32LE(1, 12)
  b.writeUInt32LE(d.byteLength, 16)
  b.writeUInt32LE(d.byteLength, 20)
  b.writeUInt8(1, 24)
  b.writeUInt8(1, 25)
  b.writeUInt32LE(Date.now() % 10000000, 26)
  b.writeUInt8(2, 54)
  b.writeUInt8(2, 55)
  b.fill(d, 66, 66 + d.byteLength)
  return b
}

function doneShake(err) {
  if (shakeTimer) { clearTimeout(shakeTimer); shakeTimer = null }
  const q = shakeQ
  shakeQ = []
  for (let i = 0; i < q.length; i++) q[i](err)
}

function onRx(_idx, data) {
  try {
    const b = Buffer.from(data)
    if (b.byteLength < 16) return
    const f = b.readUInt8(0)
    const t = b.readUInt16LE(2)
    const p2 = b.readUInt16LE(6)
    if (f === 1 && t === 1) {
      sidePort = p2
      doneShake(null)
    } else if (f === 1 && (t === 4 || t === 5)) {
      const p = b.subarray(16)
      if (p.byteLength < 66) return
      const tid = p.readUInt32LE(0)
      const seq = p.readUInt32LE(12)
      const len = p.readUInt32LE(20)
      const op = p.readUInt8(25)
      if (!sessMap[tid]) sessMap[tid] = { c: {}, n: 0, cnt: 0 }
      const s = sessMap[tid]
      if (!s.c[seq]) { s.c[seq] = p.subarray(66, 66 + len); s.n++ }
      if (op === 1) s.cnt = seq
      if (s.cnt > 0 && s.n === s.cnt) {
        const arr = []
        for (let i = 1; i <= s.cnt; i++) arr.push(s.c[i])
        delete sessMap[tid]
        const h = reqMap[tid]
        if (h) {
          delete reqMap[tid]
          if (h.t) clearTimeout(h.t)
          try {
            h.cb(null, JSON.parse(Buffer.concat(arr).toString('utf-8')))
          } catch (e) {
            h.cb('JSON Error', null)
          }
        }
      }
    } else if (f === 1 && t === 2) {
      sidePort = 0
    }
  } catch (e) {}
}

function req(payload, ms, cb) {
  try {
    if (!ble) ble = __$$R$$__('@zos/ble')
    if (!bleReady) {
      bleReady = true
      ble.createConnect(onRx)
    }
    if (!ble.connectStatus()) {
      cb(trText('btOff'), null)
      return
    }
    const run = (err) => {
      if (err) { cb(err, null); return }
      const tid = traceSeq++
      const t = setTimeout(() => {
        if (reqMap[tid]) {
          delete reqMap[tid]
          sidePort = 0
          cb(trText('timeout'), null)
        }
      }, ms || 12000)
      reqMap[tid] = { t, cb }
      const frame = makeBin(4, sidePort, makePayload(tid, payload))
      ble.send(frame.buffer, frame.byteLength)
    }
    if (sidePort > 0) { run(null); return }
    shakeQ.push(run)
    if (shakeTimer) return
    shakeTimer = setTimeout(() => {
      sidePort = 0
      doneShake(trText('noZepp'))
    }, 5000)
    const shake = makeBin(1, 0, Buffer.from([APP_ID & 0xff]))
    ble.send(shake.buffer, shake.byteLength)
  } catch (e) {
    cb(String(e), null)
  }
}

function clearList(arr) {
  for (let i = 0; i < arr.length; i++) {
    try { deleteWidget(arr[i]) } catch (e) {}
  }
  arr.length = 0
}

function resetPlayerRefs() {
  playerBuilt = false
  cardBgW = null
  cardBarW = null
  titleW = null
  artistW = null
  barFillW = null
  timeTextW = null
  seekBackW = null
  seekFwdW = null
  volW = null
  playBtnW = null
  likeBtnW = null
  lastBarW = -1
  lastAccent = -1
  lastBg = -1
}

function addUi(type, props) {
  const w = createWidget(type, props)
  uiW.push(w)
  return w
}

function addBody(type, props) {
  const w = createWidget(type, props)
  bodyW.push(w)
  return w
}

function stopTimers() {
  if (tickTimer) { clearTimeout(tickTimer); tickTimer = null }
  if (syncTimer) { clearTimeout(syncTimer); syncTimer = null }
}

function setPosAnchor(sec) {
  st.pos = Math.max(0, sec || 0)
  posBase = st.pos
  posBaseAt = Date.now()
}

function syncState(redraw, prevTitle, retriesLeft) {
  if (stateBusy) return
  stateBusy = true
  req({ method: 'GET_STATE' }, 5000, (err, d) => {
    stateBusy = false
    if (!err && d && !d.error) {
      if (d.title) st.title = String(d.title)
      if (d.artist !== undefined) st.artist = String(d.artist)
      st.playing = !!d.playing
      if (typeof d.dur === 'number') st.dur = d.dur
      if (typeof d.pos === 'number') setPosAnchor(d.pos)
      if (typeof d.vol === 'number') st.vol = d.vol
      if (typeof d.accent === 'number' && d.accent > 0) st.accent = d.accent
      if (typeof d.bg === 'number' && d.bg > 0) st.bg = d.bg
      if (typeof d.liked === 'boolean') st.liked = d.liked
      if (redraw) {
        if (viewMode === 'player') drawPlayer()
        else if (viewMode === 'library') drawMiniBar()
      }
      // Se pediu troca de faixa e ainda nao atualizou no celular, tenta de novo rapidamente
      const stillWaiting = prevTitle === '__DUR__' ? (st.dur === 0) : (st.title === prevTitle)
      if (prevTitle !== undefined && retriesLeft > 0 && stillWaiting) {
        scheduleSyncAfter(650, prevTitle, retriesLeft - 1)
      }
    }
  })
}

function scheduleSyncAfter(ms, prevTitle, retriesLeft) {
  if (syncTimer) { clearTimeout(syncTimer); syncTimer = null }
  syncTimer = setTimeout(() => {
    syncTimer = null
    syncState(true, prevTitle, retriesLeft || 0)
  }, ms)
}

function startLocalTick() {
  if (tickTimer) { clearTimeout(tickTimer); tickTimer = null }
  if (viewMode !== 'player') return
  tickTimer = setTimeout(function tick() {
    if (viewMode !== 'player' || !playerBuilt) return
    if (st.playing) {
      const elapsed = Math.floor((Date.now() - posBaseAt) / 1000)
      const nextPos = posBase + Math.max(0, elapsed)
      const clamped = st.dur > 0 ? Math.min(st.dur, nextPos) : nextPos
      if (clamped !== st.pos) {
        st.pos = clamped
        updateProgressInPlace()
        if (st.dur > 0 && st.pos >= st.dur) {
          scheduleSyncAfter(500, st.title, 2)
        }
      }
    }
    tickTimer = setTimeout(tick, 1000)
  }, 1000)
}

function updateVolInPlace() {
  if (viewMode !== 'player' || !volW) return
  try { volW.setProperty(prop.TEXT, 'Vol ' + st.vol + '%') } catch (e) {}
}

function updatePlayBtnInPlace() {
  if (viewMode !== 'player' || !playBtnW) return
  try {
    playBtnW.setProperty(prop.MORE, {
      x: 120, y: 196, w: 80, h: 66, radius: 33,
      normal_color: st.accent, press_color: 0xffffff,
      text: st.playing ? '||' : '>', text_size: 26
    })
  } catch (e) {}
}

function updateLikeBtnInPlace() {
  if (viewMode !== 'player' || !likeBtnW) return
  try {
    likeBtnW.setProperty(prop.MORE, {
      x: 14, y: 274, w: 68, h: 40, radius: 20,
      normal_color: st.liked ? st.accent : 0x1e1e1e, press_color: 0xff3355,
      text: st.liked ? 'Like*' : 'Like', text_size: 14
    })
  } catch (e) {}
}

function updateProgressInPlace() {
  if (viewMode !== 'player' || !playerBuilt) return
  try {
    if (timeTextW) {
      timeTextW.setProperty(prop.TEXT, fmtTime(st.pos) + ' / ' + fmtTime(st.dur))
    }
    const pct = st.dur > 0 ? Math.min(1, st.pos / st.dur) : 0
    const fillW = Math.max(6, Math.floor(264 * pct))
    if (barFillW && (fillW !== lastBarW || st.accent !== lastAccent)) {
      lastBarW = fillW
      barFillW.setProperty(prop.MORE, {
        x: 28, y: 158, w: fillW, h: 6, radius: 3, color: st.accent
      })
    }
  } catch (e) {}
}

function updatePlayerInPlace() {
  try {
    if (st.bg !== lastBg) {
      lastBg = st.bg
      if (cardBgW) cardBgW.setProperty(prop.MORE, { x: 12, y: 104, w: 296, h: 164, radius: 18, color: st.bg })
      if (seekBackW) seekBackW.setProperty(prop.MORE, { x: 22, y: 168, w: 72, h: 24, radius: 8, normal_color: st.bg, press_color: 0x333333, text: '-15s', text_size: 13 })
      if (seekFwdW) seekFwdW.setProperty(prop.MORE, { x: 226, y: 168, w: 72, h: 24, radius: 8, normal_color: st.bg, press_color: 0x333333, text: '+15s', text_size: 13 })
    }
    if (st.accent !== lastAccent) {
      if (cardBarW) cardBarW.setProperty(prop.MORE, { x: 34, y: 104, w: 252, h: 3, color: st.accent })
    }
    if (titleW) titleW.setProperty(prop.TEXT, (st.title || 'TunePulse').slice(0, 22))
    if (artistW) artistW.setProperty(prop.TEXT, (st.artist || trText('tapLib')).slice(0, 26))
    updateProgressInPlace()
    updatePlayBtnInPlace()
    updateLikeBtnInPlace()
    updateVolInPlace()
    lastAccent = st.accent
  } catch (e) {}
}

function sendCmd(cmd, arg) {
  if (cmd === 'playpause') {
    st.playing = !st.playing
    setPosAnchor(st.pos)
    if (viewMode === 'player') updatePlayBtnInPlace()
    else if (viewMode === 'library') drawMiniBar()
  } else if (cmd === 'volup') {
    st.vol = Math.min(100, st.vol + 7)
    updateVolInPlace()
  } else if (cmd === 'voldown') {
    st.vol = Math.max(0, st.vol - 7)
    updateVolInPlace()
  } else if (cmd === 'like') {
    st.liked = !st.liked
    updateLikeBtnInPlace()
  } else if (cmd === 'seekfwd') {
    setPosAnchor(st.dur > 0 ? Math.min(st.dur, st.pos + 15) : st.pos + 15)
    updateProgressInPlace()
  } else if (cmd === 'seekback') {
    setPosAnchor(Math.max(0, st.pos - 15))
    updateProgressInPlace()
  }

  const beforeTitle = st.title
  req({ method: 'MEDIA_CMD', params: { cmd, arg: arg !== undefined ? arg : '' } }, 5000, (err, d) => {
    if (!err && d && typeof d.vol === 'number' && (cmd === 'volup' || cmd === 'voldown')) {
      st.vol = d.vol
      updateVolInPlace()
      return
    }
    if (cmd === 'next' || cmd === 'prev' || cmd === 'queueitem' || cmd === 'dislike') {
      scheduleSyncAfter(380, beforeTitle, 2)
    }
  })
}

function drawPlayer() {
  if (viewMode === 'player' && playerBuilt) {
    updatePlayerInPlace()
    startLocalTick()
    return
  }

  viewMode = 'player'
  clearList(bodyW)
  clearList(uiW)
  resetPlayerRefs()

  addUi(widget.BUTTON, {
    x: 12, y: 66, w: 112, h: 32, radius: 16,
    normal_color: 0x1c1c1c, press_color: 0x333333,
    text: trText('queue'), text_size: 14,
    click_func: openQueue
  })
  addUi(widget.BUTTON, {
    x: 132, y: 66, w: 176, h: 32, radius: 16,
    normal_color: 0x1c1c1c, press_color: 0x333333,
    text: trText('lib'), text_size: 14,
    click_func: openLibrary
  })

  cardBgW = addUi(widget.FILL_RECT, {
    x: 12, y: 104, w: 296, h: 164, radius: 18, color: st.bg
  })
  cardBarW = addUi(widget.FILL_RECT, {
    x: 34, y: 104, w: 252, h: 3, color: st.accent
  })

  titleW = addUi(widget.TEXT, {
    x: 20, y: 110, w: 280, h: 26, color: 0xffffff,
    text_size: 19, align_h: align.CENTER_H,
    text: (st.title || 'TunePulse').slice(0, 22)
  })
  artistW = addUi(widget.TEXT, {
    x: 20, y: 136, w: 280, h: 20, color: 0xcccccc,
    text_size: 14, align_h: align.CENTER_H,
    text: (st.artist || trText('tapLib')).slice(0, 26)
  })

  addUi(widget.FILL_RECT, {
    x: 28, y: 158, w: 264, h: 6, radius: 3, color: 0x2c2c2c
  })
  const pct = st.dur > 0 ? Math.min(1, st.pos / st.dur) : 0
  const fillW = Math.max(6, Math.floor(264 * pct))
  lastBarW = fillW
  barFillW = addUi(widget.FILL_RECT, {
    x: 28, y: 158, w: fillW, h: 6, radius: 3, color: st.accent
  })
  seekBackW = addUi(widget.BUTTON, {
    x: 22, y: 168, w: 72, h: 24, radius: 8,
    normal_color: st.bg, press_color: 0x333333,
    text: '-15s', text_size: 13,
    click_func: () => sendCmd('seekback')
  })
  timeTextW = addUi(widget.TEXT, {
    x: 98, y: 170, w: 124, h: 20, color: 0xbbbbbb,
    text_size: 13, align_h: align.CENTER_H,
    text: fmtTime(st.pos) + ' / ' + fmtTime(st.dur)
  })
  seekFwdW = addUi(widget.BUTTON, {
    x: 226, y: 168, w: 72, h: 24, radius: 8,
    normal_color: st.bg, press_color: 0x333333,
    text: '+15s', text_size: 13,
    click_func: () => sendCmd('seekfwd')
  })

  addUi(widget.BUTTON, {
    x: 26, y: 204, w: 74, h: 50, radius: 25,
    normal_color: 0x242424, press_color: 0x444444,
    text: '|<', text_size: 20,
    click_func: () => sendCmd('prev')
  })
  playBtnW = addUi(widget.BUTTON, {
    x: 120, y: 196, w: 80, h: 66, radius: 33,
    normal_color: st.accent, press_color: 0xffffff,
    text: st.playing ? '||' : '>', text_size: 26,
    click_func: () => sendCmd('playpause')
  })
  addUi(widget.BUTTON, {
    x: 220, y: 204, w: 74, h: 50, radius: 25,
    normal_color: 0x242424, press_color: 0x444444,
    text: '>|', text_size: 20,
    click_func: () => sendCmd('next')
  })

  likeBtnW = addUi(widget.BUTTON, {
    x: 14, y: 274, w: 68, h: 40, radius: 20,
    normal_color: st.liked ? st.accent : 0x1e1e1e, press_color: 0xff3355,
    text: st.liked ? 'Like*' : 'Like', text_size: 14,
    click_func: () => sendCmd('like')
  })
  addUi(widget.BUTTON, {
    x: 88, y: 274, w: 68, h: 40, radius: 20,
    normal_color: 0x1e1e1e, press_color: 0x444444,
    text: 'Skip-', text_size: 14,
    click_func: () => sendCmd('dislike')
  })
  addUi(widget.BUTTON, {
    x: 162, y: 274, w: 68, h: 40, radius: 20,
    normal_color: 0x1e1e1e, press_color: st.accent,
    text: 'Shuf', text_size: 14,
    click_func: () => sendCmd('shuffle')
  })
  addUi(widget.BUTTON, {
    x: 236, y: 274, w: 70, h: 40, radius: 20,
    normal_color: 0x1e1e1e, press_color: st.accent,
    text: 'Rep', text_size: 14,
    click_func: () => sendCmd('repeat')
  })

  addUi(widget.BUTTON, {
    x: 22, y: 322, w: 78, h: 44, radius: 22,
    normal_color: 0x1a1a1a, press_color: st.accent,
    text: '-', text_size: 24,
    click_func: () => sendCmd('voldown')
  })
  volW = addUi(widget.TEXT, {
    x: 108, y: 332, w: 104, h: 24, color: 0xdddddd,
    text_size: 15, align_h: align.CENTER_H,
    text: 'Vol ' + st.vol + '%'
  })
  addUi(widget.BUTTON, {
    x: 220, y: 322, w: 78, h: 44, radius: 22,
    normal_color: 0x1a1a1a, press_color: st.accent,
    text: '+', text_size: 24,
    click_func: () => sendCmd('volup')
  })

  lastAccent = st.accent
  lastBg = st.bg
  playerBuilt = true
  startLocalTick()
}

function openQueue() {
  stopTimers()
  clearList(uiW)
  clearList(bodyW)
  resetPlayerRefs()
  viewMode = 'queue'

  addUi(widget.BUTTON, {
    x: 12, y: 66, w: 144, h: 38, radius: 19,
    normal_color: 0x262626, press_color: 0x444444,
    text: trText('player'), text_size: 15,
    click_func: () => { drawPlayer(); syncState(true) }
  })
  addUi(widget.BUTTON, {
    x: 164, y: 66, w: 144, h: 38, radius: 19,
    normal_color: st.accent, press_color: 0xff3355,
    text: trText('refresh'), text_size: 15,
    click_func: openQueue
  })

  showMsg(trText('loadQ'), null)
  req({ method: 'GET_QUEUE' }, 8000, (err, d) => {
    if (viewMode !== 'queue') return
    if (err || (d && d.error)) { showMsg(err || d.error, openQueue); return }
    const list = (d && d.result) || []
    if (!list.length) { showMsg(trText('emptyQ'), openQueue); return }
    clearList(bodyW)
    for (let i = 0; i < list.length; i++) {
      const it = list[i]
      addBody(widget.BUTTON, {
        x: 12, y: 114 + i * 52, w: 296, h: 44, radius: 12,
        normal_color: 0x181818, press_color: st.accent,
        text: (i + 1) + '. ' + (it.title || 'Track').slice(0, 21), text_size: 16,
        click_func: () => {
          st.title = it.title || st.title
          drawPlayer()
          sendCmd('queueitem', it.qid)
        }
      })
    }
  })
}

function drawMiniBar() {
  clearList(uiW)
  resetPlayerRefs()

  addUi(widget.BUTTON, {
    x: 10, y: 66, w: 244, h: 42, radius: 14,
    normal_color: st.bg, press_color: 0x2e2e2e,
    text: '^ ' + (st.title || trText('openPlayer')).slice(0, 18), text_size: 15,
    click_func: () => { drawPlayer(); syncState(true) }
  })
  addUi(widget.BUTTON, {
    x: 260, y: 66, w: 50, h: 42, radius: 14,
    normal_color: st.accent, press_color: 0xff3355,
    text: st.playing ? '||' : '>', text_size: 18,
    click_func: () => sendCmd('playpause')
  })

  const defs = [
    { id: 'pl', label: trText('playlists'), x: 10, fn: () => loadPlaylists(false) },
    { id: 'rec', label: trText('mix'), x: 112, fn: () => loadRecommended(false) },
    { id: 'src', label: trText('search'), x: 214, fn: openSearch }
  ]
  for (let i = 0; i < defs.length; i++) {
    const d = defs[i]
    addUi(widget.BUTTON, {
      x: d.x, y: 116, w: 96, h: 36, radius: 18,
      normal_color: activeTab === d.id ? st.accent : 0x1e1e1e,
      press_color: 0xff3355,
      text: d.label, text_size: 15,
      click_func: () => { activeTab = d.id; drawMiniBar(); d.fn() }
    })
  }
}

function openLibrary() {
  stopTimers()
  resetPlayerRefs()
  viewMode = 'library'
  drawMiniBar()
  if (activeTab === 'rec') loadRecommended(false)
  else if (activeTab === 'src') openSearch()
  else loadPlaylists(false)
}

function showMsg(txt, retry) {
  clearList(bodyW)
  qW = null
  addBody(widget.TEXT, {
    x: 14, y: 176, w: 292, h: 56, color: 0xff5566,
    text_size: 16, align_h: align.CENTER_H, text: String(txt).slice(0, 42)
  })
  if (retry) {
    addBody(widget.BUTTON, {
      x: 55, y: 242, w: 210, h: 44, radius: 22,
      normal_color: 0x2a2a2a, press_color: st.accent,
      text: trText('reload'), text_size: 17, click_func: retry
    })
  }
}

function playTrack(tr, listId) {
  st.title = (tr.title || 'TunePulse').slice(0, 26)
  st.artist = trText('loading')
  st.playing = true
  setPosAnchor(0)
  st.dur = 0
  drawPlayer()
  // Mantem listId quando vindo de playlist para que >| va para a proxima musica da playlist
  req({ method: 'PLAY_TRACK', params: { videoId: tr.videoId, listId: listId || '' } }, 8000, () => {
    scheduleSyncAfter(1000, '__DUR__', 3)
  })
}

function renderPlaylists(list) {
  clearList(bodyW)
  for (let i = 0; i < list.length; i++) {
    const pl = list[i]
    const isLiked = pl.id === 'LM'
    const label = isLiked ? trText('liked') : (pl.title || 'Playlist')
    addBody(widget.BUTTON, {
      x: 12, y: 162 + i * 54, w: 296, h: 46, radius: 14,
      normal_color: isLiked ? 0x3b0b16 : 0x181818, press_color: st.accent,
      text: (isLiked ? '* ' : '') + label.slice(0, 21),
      text_size: 18,
      click_func: () => loadTracks(pl.id, label)
    })
  }
}

function loadPlaylists(force) {
  if (!force && plCache && plCache.length) {
    renderPlaylists(plCache)
    return
  }
  showMsg(trText('loadPl'), null)
  req({ method: 'GET_PLAYLISTS' }, 12000, (err, d) => {
    if (viewMode !== 'library') return
    if (err || (d && d.error)) { showMsg(err || d.error, () => loadPlaylists(true)); return }
    const list = (d && d.result) || []
    if (!list.length) { showMsg(trText('noPl'), () => loadPlaylists(true)); return }
    plCache = list
    renderPlaylists(list)
  })
}

function renderRecommended(tracks) {
  clearList(bodyW)
  addBody(widget.BUTTON, {
    x: 12, y: 162, w: 296, h: 38, radius: 12,
    normal_color: 0x262626, press_color: st.accent,
    text: trText('refreshMix'), text_size: 15, click_func: () => loadRecommended(true)
  })
  for (let i = 0; i < tracks.length; i++) {
    const tr = tracks[i]
    addBody(widget.BUTTON, {
      x: 12, y: 208 + i * 52, w: 296, h: 44, radius: 12,
      normal_color: 0x181818, press_color: st.accent,
      text: (tr.title || 'Track').slice(0, 23), text_size: 17,
      click_func: () => playTrack(tr, '')
    })
  }
}

function loadRecommended(force) {
  if (!force && recCache && recCache.length) {
    renderRecommended(recCache)
    return
  }
  showMsg(trText('loadMix'), null)
  req({ method: 'GET_RECOMMENDED' }, 14000, (err, d) => {
    if (viewMode !== 'library') return
    if (err || (d && d.error)) { showMsg(err || d.error, () => loadRecommended(true)); return }
    const tracks = (d && d.result) || []
    if (!tracks.length) { showMsg(trText('noMix'), () => loadRecommended(true)); return }
    recCache = tracks
    renderRecommended(tracks)
  })
}

function renderTracks(listId, plTitle, tracks) {
  clearList(bodyW)
  addBody(widget.BUTTON, {
    x: 12, y: 162, w: 108, h: 40, radius: 12,
    normal_color: 0x2a2a2a, press_color: 0x444444,
    text: trText('back'), text_size: 16, click_func: () => loadPlaylists(false)
  })
  addBody(widget.BUTTON, {
    x: 128, y: 162, w: 180, h: 40, radius: 12,
    normal_color: st.accent, press_color: 0xff3355,
    text: trText('playAll'), text_size: 16,
    click_func: () => {
      st.title = (plTitle || 'Playlist').slice(0, 26)
      st.artist = trText('loading')
      st.playing = true
      setPosAnchor(0)
      st.dur = 0
      drawPlayer()
      req({ method: 'PLAY_LIST', params: { listId } }, 8000, () => {
        scheduleSyncAfter(1000, '__DUR__', 3)
      })
    }
  })
  for (let i = 0; i < tracks.length; i++) {
    const tr = tracks[i]
    addBody(widget.BUTTON, {
      x: 12, y: 210 + i * 52, w: 296, h: 44, radius: 12,
      normal_color: 0x181818, press_color: st.accent,
      text: (i + 1) + '. ' + (tr.title || 'Track').slice(0, 20), text_size: 17,
      click_func: () => playTrack(tr, listId)
    })
  }
}

function loadTracks(listId, plTitle) {
  if (tracksCache[listId] && tracksCache[listId].length) {
    renderTracks(listId, plTitle, tracksCache[listId])
    return
  }
  showMsg(trText('loadTr'), null)
  req({ method: 'GET_TRACKS', params: { playlistId: listId } }, 12000, (err, d) => {
    if (viewMode !== 'library') return
    if (err || (d && d.error)) { showMsg(err || d.error, () => loadTracks(listId, plTitle)); return }
    const tracks = (d && d.result) || []
    tracksCache[listId] = tracks
    renderTracks(listId, plTitle, tracks)
  })
}

function showSearchResults(tracks) {
  clearList(bodyW)
  addBody(widget.BUTTON, {
    x: 12, y: 162, w: 144, h: 38, radius: 12,
    normal_color: 0x2a2a2a, press_color: 0x444444,
    text: trText('newSearch'), text_size: 15, click_func: openSearch
  })
  addBody(widget.BUTTON, {
    x: 164, y: 162, w: 144, h: 38, radius: 12,
    normal_color: st.accent, press_color: 0xff3355,
    text: trText('voiceShort'), text_size: 15, click_func: runVoiceSearch
  })
  for (let i = 0; i < tracks.length; i++) {
    const tr = tracks[i]
    addBody(widget.BUTTON, {
      x: 12, y: 208 + i * 52, w: 296, h: 44, radius: 12,
      normal_color: 0x181818, press_color: st.accent,
      text: (tr.title || 'Track').slice(0, 23), text_size: 17,
      click_func: () => playTrack(tr, '')
    })
  }
}

function runTextSearch() {
  if (!queryText.trim()) return
  showMsg(trText('searching') + queryText + '...', null)
  req({ method: 'SEARCH', params: { q: queryText } }, 12000, (err, d) => {
    if (viewMode !== 'library') return
    if (err || (d && d.error)) { showMsg(err || d.error, openSearch); return }
    const tracks = (d && d.result) || []
    if (!tracks.length) { showMsg(trText('noRes'), openSearch); return }
    showSearchResults(tracks)
  })
}

function runVoiceSearch() {
  showMsg(trText('speak'), null)
  req({ method: 'VOICE_SEARCH' }, 20000, (err, d) => {
    if (viewMode !== 'library') return
    if (err || (d && d.error)) { showMsg(err || d.error, openSearch); return }
    const tracks = (d && d.result) || []
    if (!tracks.length) { showMsg(trText('noRes'), openSearch); return }
    showSearchResults(tracks)
  })
}

function redrawQuery() {
  if (qW) { try { deleteWidget(qW) } catch (e) {} }
  qW = addBody(widget.TEXT, {
    x: 12, y: 210, w: 296, h: 26, color: 0xffffff,
    text_size: 16, align_h: align.CENTER_H,
    text: queryText ? queryText : trText('typeHint')
  })
}

function openSearch() {
  clearList(bodyW)
  qW = null
  addBody(widget.BUTTON, {
    x: 12, y: 162, w: 296, h: 40, radius: 14,
    normal_color: st.accent, press_color: 0xff3355,
    text: trText('voiceBtn'), text_size: 16, click_func: runVoiceSearch
  })
  redrawQuery()
  const rows = ['ABCDEFG', 'HIJKLMN', 'OPQRSTU', 'VWXYZ']
  for (let r = 0; r < rows.length; r++) {
    const row = rows[r]
    for (let c = 0; c < row.length; c++) {
      const ch = row[c]
      addBody(widget.BUTTON, {
        x: 10 + c * 43, y: 242 + r * 40, w: 39, h: 36, radius: 8,
        normal_color: 0x1e1e1e, press_color: st.accent,
        text: ch, text_size: 15,
        click_func: () => {
          if (queryText.length < 24) { queryText += ch.toLowerCase(); redrawQuery() }
        }
      })
    }
  }
  addBody(widget.BUTTON, {
    x: 225, y: 362, w: 82, h: 36, radius: 8,
    normal_color: 0x333333, press_color: 0x555555,
    text: trText('del'), text_size: 14,
    click_func: () => { queryText = queryText.slice(0, -1); redrawQuery() }
  })
  addBody(widget.BUTTON, {
    x: 10, y: 406, w: 144, h: 42, radius: 12,
    normal_color: 0x282828, press_color: 0x444444,
    text: trText('space'), text_size: 15,
    click_func: () => {
      if (queryText.length < 24) { queryText += ' '; redrawQuery() }
    }
  })
  addBody(widget.BUTTON, {
    x: 162, y: 406, w: 148, h: 42, radius: 12,
    normal_color: st.accent, press_color: 0xff3355,
    text: trText('search'), text_size: 16, click_func: runTextSearch
  })
}

Page({
  build() {
    initLang()
    st.artist = trText('ready')
    createWidget(widget.FILL_RECT, { x: 0, y: 0, w: 320, h: 380, color: 0x050505 })
    drawPlayer()
    setTimeout(() => syncState(true), 50)
  }
})
