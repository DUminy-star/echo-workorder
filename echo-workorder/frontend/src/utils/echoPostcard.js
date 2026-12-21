/**
 * v1.3「修复回声签」：只用一张已闭环工单的真实字段，生成可保存、可打印的独立 SVG。
 * 所有来自工单的文字都先做 XML 转义；不含虚构编号、随机天气或与工单无关的装饰数据。
 */
export function escapeXml(value) {
  return String(value ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;')
}

export function postcardDuration(ticket) {
  const start = new Date(ticket?.createdAt).getTime()
  const end = new Date(ticket?.closedAt).getTime()
  if (!Number.isFinite(start) || !Number.isFinite(end) || end < start) return '已闭环'
  const minutes = Math.round((end - start) / 60000)
  if (minutes < 1) return '不到 1 分钟'
  if (minutes < 60) return `${minutes} 分钟`
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours < 24) return rest ? `${hours} 小时 ${rest} 分钟` : `${hours} 小时`
  return `${Math.floor(hours / 24)} 天 ${hours % 24} 小时`
}

function wrapText(value, perLine = 25, maxLines = 2) {
  const chars = Array.from(String(value || '').trim())
  if (!chars.length) return ['这一声，被认真听见，也被认真回应。']
  const lines = []
  let cursor = 0
  while (cursor < chars.length && lines.length < maxLines) {
    const remainOnLast = chars.length - cursor
    if (lines.length === maxLines - 1 && remainOnLast > perLine) {
      lines.push(chars.slice(cursor, cursor + perLine - 1).join('') + '…')
      break
    }
    lines.push(chars.slice(cursor, cursor + perLine).join(''))
    cursor += perLine
  }
  return lines
}

function dateStamp(value) {
  if (!value) return ''
  return String(value).slice(0, 10).replace(/-/g, '.')
}

function shortName(value, fallback = '后勤维修师傅') {
  const name = String(value || '').trim()
  if (!name) return fallback
  return name.length > 8 ? name.slice(0, 8) + '…' : name
}

export function buildEchoPostcardSvg(ticket) {
  const t = ticket || {}
  const safeTitle = escapeXml(t.title || '校园维修已闭环')
  const ticketNo = escapeXml(t.ticketNo || '')
  const place = escapeXml(t.locationName || t.locationText || '校园')
  const category = escapeXml(t.categoryName || '校园维修')
  const tech = escapeXml(shortName(t.assigneeName))
  const techTitle = escapeXml(t.assigneeTitle || '维修人员')
  const feedback = String(t.feedback || '').replace(/\s+/g, ' ').trim()
  const quoteLines = wrapText(feedback, 25, feedback.length > 100 ? 3 : 2)
  const quoteMarkup = quoteLines.map((line, index) => `<text x="450" y="${index === 0 ? 346 : 346 + index * 44}" class="quote">${index === 0 ? '“' : ''}${escapeXml(line)}${index === quoteLines.length - 1 ? '”' : ''}</text>`).join('')
  const quoteY = 346 + quoteLines.length * 44
  const satisfaction = Math.min(5, Math.max(0, Number(t.satisfaction) || 0))
  const stars = '★'.repeat(satisfaction) + '☆'.repeat(5 - satisfaction)
  const echoCount = Number(t.echoCount) || 0
  const resonanceCount = Number(t.resonanceCount) || 0
  const voiceCount = Array.isArray(t.voices) ? t.voices.length : 0
  const echoes = echoCount + resonanceCount
  const signalText = echoes > 0
    ? `${escapeXml(t.echoCount || 0)} 条回声 · ${escapeXml(t.resonanceCount || 0)} 声共鸣`
    : '一声报修，被认真听见'
  const duration = escapeXml(postcardDuration(t))
  const closedAt = escapeXml(dateStamp(t.closedAt))
  const stampYear = closedAt.slice(0, 4) || '2026'
  const serial = `ECHO · ${escapeXml(String(t.id || 0).padStart(4, '0'))} / ${escapeXml(dateStamp(t.closedAt).replace(/\./g, ''))}`
  const reviewer = escapeXml(shortName(t.reporterName, '报修人'))
  const quoteFallback = feedback ? '' : '这一声，被认真听见，也被认真回应。'

  return `<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="620" viewBox="0 0 1200 620" role="img" aria-label="修复回声签 ${ticketNo}">
  <defs>
    <linearGradient id="pcBg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#1a4b3e"/><stop offset=".52" stop-color="#123c32"/><stop offset="1" stop-color="#09251f"/></linearGradient>
    <radialGradient id="pcWarm" cx=".93" cy=".06" r=".55"><stop offset="0" stop-color="#eeb16a" stop-opacity=".34"/><stop offset=".52" stop-color="#d9914e" stop-opacity=".09"/><stop offset="1" stop-color="#d9914e" stop-opacity="0"/></radialGradient>
    <radialGradient id="pcSeal" cx=".36" cy=".28" r=".8"><stop offset="0" stop-color="#ffe8b5"/><stop offset=".58" stop-color="#e6aa5d"/><stop offset="1" stop-color="#bd7a39"/></radialGradient>
    <pattern id="pcDots" width="22" height="22" patternUnits="userSpaceOnUse"><circle cx="2" cy="2" r="1" fill="#f9d48f" opacity=".25"/></pattern>
    <clipPath id="pcRound"><rect width="1200" height="620" rx="36"/></clipPath>
  </defs>
  <g clip-path="url(#pcRound)">
    <rect width="1200" height="620" fill="url(#pcBg)"/>
    <rect width="1200" height="620" fill="url(#pcWarm)"/>
    <rect x="544" width="656" height="620" fill="url(#pcDots)" opacity=".4"/>
    <g fill="none" stroke="#f0c178">
      <circle cx="224" cy="299" r="198" opacity=".10" stroke-width="1.2"/><circle cx="224" cy="299" r="165" opacity=".15" stroke-width="1.2" stroke-dasharray="3 8"/>
      <circle cx="224" cy="299" r="132" opacity=".26" stroke-width="1.4"/><circle cx="224" cy="299" r="109" opacity=".20" stroke-width="1" stroke-dasharray="2 6"/>
    </g>
    <g fill="none" stroke="#efc37c" opacity=".14"><path d="M 62 93 C 168 47, 261 80, 319 158" stroke-width="1.2" stroke-dasharray="2 8"/><path d="M 95 508 C 166 443, 269 440, 327 388" stroke-width="1.2" stroke-dasharray="2 8"/></g>
    <circle cx="224" cy="299" r="91" fill="#061e19" opacity=".32"/>
    <circle cx="224" cy="299" r="82" fill="url(#pcSeal)" stroke="#ffe9bd" stroke-opacity=".65" stroke-width="1.5"/>
    <circle cx="224" cy="299" r="72" fill="none" stroke="#5d4121" stroke-opacity=".38" stroke-width="1"/>
    <text x="224" y="271" text-anchor="middle" font-family="'Microsoft YaHei','PingFang SC',sans-serif" font-size="13" letter-spacing="4" fill="#4e371d">REPAIR ECHO</text>
    <text x="224" y="322" text-anchor="middle" font-family="'SimSun','Songti SC','STSong',serif" font-size="43" font-weight="700" fill="#183c31">已修复</text>
    <text x="224" y="347" text-anchor="middle" font-family="'Microsoft YaHei','PingFang SC',sans-serif" font-size="11" letter-spacing="3" fill="#68491e">验收闭环 · 回声留存</text>
    <path d="M 125 414 H 323" stroke="#e9bb75" stroke-width="1" opacity=".35"/>
    <text x="224" y="444" text-anchor="middle" font-family="'Microsoft YaHei','PingFang SC',sans-serif" font-size="15" letter-spacing="2" fill="#f4d290">${echoes > 0 ? '这一声，有了回响。' : '这一声，被认真听见。'}</text>
    <text x="66" y="62" font-family="'Microsoft YaHei','PingFang SC',sans-serif" font-size="13" letter-spacing="2.4" fill="#e1b477">回声工单 · ECHO WORKORDER</text>
    <g transform="translate(65 532)"><rect width="320" height="34" rx="17" fill="#08291f" fill-opacity=".45" stroke="#f0c37b" stroke-opacity=".2"/><text x="160" y="22" text-anchor="middle" font-family="Consolas,'Microsoft YaHei',monospace" font-size="11" letter-spacing="1.6" fill="#e8c48f">${serial}</text></g>
  </g>

  <g font-family="'Microsoft YaHei','PingFang SC',sans-serif">
    <text x="450" y="73" font-size="15" font-weight="700" letter-spacing="4.5" fill="#f0b96f">修复回声签 · REPAIR ECHO POSTCARD</text>
    <text x="450" y="127" font-family="'SimSun','Songti SC','STSong',serif" font-size="50" font-weight="700" letter-spacing="1" fill="#fff7e4">一张工单的回响</text>
    <text x="451" y="160" font-size="12.5" letter-spacing=".6" fill="#a9c7b8">${place}　·　${category}　·　${closedAt} 验收闭环</text>
    <path d="M451 183 H1112" stroke="#eac28a" stroke-width="1" opacity=".25"/>
    <text x="451" y="222" font-family="'SimSun','Songti SC','STSong',serif" font-size="27" font-weight="700" fill="#f7ecd4">${safeTitle}</text>
    <text x="451" y="255" font-size="11.5" letter-spacing="1.2" fill="#a6c0b2">维修单号　${ticketNo}</text>
    <text x="450" y="307" font-family="'SimSun','Songti SC','STSong',serif" font-size="14" fill="#d4b88b">报修人写下的这一声</text>
    <g fill="#ffe7b9" font-family="'SimSun','Songti SC','STSong',serif" font-size="22" font-weight="600">
      ${quoteMarkup || `<text x="450" y="366" class="quote">“${quoteFallback}”</text>`}
    </g>
    <text x="451" y="${quoteY + 7}" font-size="11.5" fill="#c5ad88">—— ${reviewer}　<tspan fill="#f1bd73">${stars}</tspan> ${satisfaction}.0 / 5.0 星</text>
    <path d="M451 ${Math.max(478, quoteY + 34)} H1112" stroke="#eac28a" stroke-width="1" opacity=".19"/>

    <text x="451" y="531" font-size="10.5" letter-spacing="1.6" fill="#9ebfae">维修用时</text>
    <text x="451" y="560" font-family="'SimSun','Songti SC',serif" font-size="22" font-weight="700" fill="#ffe0a7">${duration}</text>
    <text x="608" y="531" font-size="10.5" letter-spacing="1.6" fill="#9ebfae">这一声汇聚了</text>
    <text x="608" y="560" font-size="16" font-weight="650" fill="#ffd9aa">${signalText}</text>
    <text x="608" y="581" font-size="10" fill="#9eb7a9">${voiceCount} 段原声留存 · 每一次参与都有记录</text>
    <text x="850" y="531" font-size="10.5" letter-spacing="1.6" fill="#9ebfae">把现场修好的人</text>
    <text x="850" y="560" font-family="'SimSun','Songti SC',serif" font-size="22" font-weight="700" fill="#ffe0a7">${tech}</text>
    <text x="850" y="581" font-size="10" fill="#9eb7a9">${techTitle} · 谢谢你的认真回应</text>
    <g transform="rotate(-6 1075 112)"><circle cx="1075" cy="112" r="45" fill="none" stroke="#f0bc76" stroke-width="1.5" stroke-dasharray="3 4" opacity=".68"/><text x="1075" y="108" text-anchor="middle" font-family="'SimSun','Songti SC',serif" font-size="19" font-weight="700" fill="#f6cb8a">已验收</text><text x="1075" y="126" text-anchor="middle" font-family="Consolas,monospace" font-size="9" letter-spacing="1.4" fill="#e8ba77">CLOSED</text></g>
  </g>
  <text x="1150" y="592" text-anchor="end" font-family="'Microsoft YaHei','PingFang SC',sans-serif" font-size="9.5" letter-spacing="1.2" fill="#91ad9f">REAL DATA · REAL ECHOES · ${stampYear}</text>
</svg>`
}
