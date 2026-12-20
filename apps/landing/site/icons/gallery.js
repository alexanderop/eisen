(() => {
  const $ = (s) => document.querySelector(s)
  const input = $('#q'), grid = $('#grid'), count = $('#count'), clear = $('.clear')
  const empty = $('.empty'), term = $('.term'), dice = $('.dice')
  const dialog = $('.detail'), dImg = dialog.querySelector('img')
  const dName = $('#detail-name'), dId = $('.detail-id')

  const params = new URLSearchParams(location.search)
  const exercises = params.get('collection') === 'exercises'
  const group = $('.tools select')
  const collection = exercises ? 'exercises' : 'food'
  $(`.collections a[href="?collection=${collection}"]`).setAttribute('aria-current', 'page')
  if (exercises) {
    document.title = 'Eisen exercise icons'
    $('#title em').textContent = 'gym.'
    $('.intro p').textContent = 'Find a lift, a machine or a bodyweight exercise. Choose a group or search by name.'
    $('label[for="q"]').textContent = 'Search exercise icons'
    input.placeholder = 'Search squats, rows, eGym…'
    grid.setAttribute('aria-label', 'Exercise icons')
  }

  const fold = (s) => String(s).normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase()
  // The compact diary labels omit "pudding". Old pizza file keys still
  // mention Gustavo even for generic pizzas, so don't search those as brands.
  const searchKey = ({ id, label, group }) => {
    if (group) return fold(`${label} ${group} ${id.replace(/([a-z])([A-Z])/g, '$1 $2')}`)
    const words = id.startsWith('gustavo_') && label.startsWith('Pizza ') ? '' : id.replace(/[-_]/g, ' ')
    const category = id.startsWith('ehrmann_') ? 'protein pudding' : ''
    return fold(`${label} ${words} ${category}`)
  }
  const catalog = exercises ? window.exerciseIcons : window.foodIcons
  const raw = Array.isArray(catalog) ? catalog : []
  if (exercises) {
    for (const name of new Set(raw.map(icon => icon.group))) group.add(new Option(name, name))
    group.value = params.get('group') || ''
    if (!group.value) group.selectedIndex = 0
    group.hidden = false
  }
  const icons = raw
    .filter((i) => i && i.id && i.src)
    .map((i) => ({ ...i, label: i.label || i.id, key: searchKey(i) }))
    .sort((a, b) => a.label.localeCompare(b.label, 'en'))

  if (!icons.length) {
    count.textContent = 'The icon list could not be loaded.'
    dice.disabled = true
    input.disabled = true
    return
  }

  const label = (node, text, words) => {
    node.textContent = ''
    if (!words.length) { node.textContent = text; return }
    const folded = fold(text)
    const marks = new Array(text.length).fill(false)
    for (const w of words) {
      let at = folded.indexOf(w)
      while (at !== -1) { marks.fill(true, at, at + w.length); at = folded.indexOf(w, at + w.length) }
    }
    // fold() may change length for some characters; fall back to plain text then
    if (folded.length !== text.length) { node.textContent = text; return }
    let i = 0
    while (i < text.length) {
      let j = i
      while (j < text.length && marks[j] === marks[i]) j++
      const part = text.slice(i, j)
      if (marks[i]) { const m = document.createElement('mark'); m.textContent = part; node.append(m) }
      else node.append(part)
      i = j
    }
  }

  const frag = document.createDocumentFragment()
  for (const [n, icon] of icons.entries()) {
    const li = document.createElement('li')
    const btn = document.createElement('button')
    btn.type = 'button'
    btn.className = 'tile'
    btn.dataset.n = n
    const img = document.createElement('img')
    img.src = icon.src
    img.alt = ''
    img.width = 112
    img.height = 112
    img.loading = n < 24 ? 'eager' : 'lazy'
    img.decoding = 'async'
    const name = document.createElement('span')
    name.textContent = icon.label
    btn.append(img, name)
    li.append(btn)
    icon.li = li
    icon.btn = btn
    icon.name = name
    frag.append(li)
  }
  grid.append(frag)

  let visible = icons
  let current = -1

  const plural = (n) => `${n} ${n === 1 ? 'icon' : 'icons'}`
  const apply = () => {
    const q = input.value.trim()
    const words = fold(q).split(/\s+/).filter(Boolean)
    visible = []
    for (const icon of icons) {
      const hit = (!group.value || icon.group === group.value) && words.every((w) => icon.key.includes(w))
      icon.li.hidden = !hit
      if (hit) { visible.push(icon); label(icon.name, icon.label, words) }
    }
    clear.hidden = !q
    empty.hidden = visible.length > 0
    grid.hidden = visible.length === 0
    term.textContent = q
    count.textContent = ''
    const b = document.createElement('b')
    b.textContent = plural(visible.length)
    count.append(b, group.value ? ' in ' + group.value : ' in the Android app')
    if (q) count.append(` matching “${q}”`)
    const url = new URL(location.href)
    if (q) url.searchParams.set('q', q); else url.searchParams.delete('q')
    if (group.value) url.searchParams.set('group', group.value); else url.searchParams.delete('group')
    history.replaceState(null, '', url)
  }

  const show = (icon) => {
    current = visible.indexOf(icon)
    dImg.src = icon.src
    dImg.alt = icon.label
    dName.textContent = icon.label
    dId.textContent = icon.group || icon.id
    dImg.style.animation = 'none'
    void dImg.offsetWidth
    dImg.style.animation = ''
    const solo = visible.length < 2
    dialog.querySelector('.prev').disabled = solo
    dialog.querySelector('.next').disabled = solo
    dialog.querySelector('.again').disabled = solo
    if (!dialog.open) dialog.showModal()
  }

  const step = (d) => { if (visible.length) show(visible[(current + d + visible.length) % visible.length]) }

  const random = () => {
    const pool = visible.length ? visible : icons
    if (pool.length > 1) {
      let pick
      do pick = pool[Math.floor(Math.random() * pool.length)]
      while (pool.indexOf(pick) === current)
      return pick
    }
    return pool[0]
  }

  const highlight = (icon) => {
    document.querySelectorAll('.tile.picked').forEach((t) => t.classList.remove('picked'))
    icon.btn.classList.add('picked')
    const smooth = !matchMedia('(prefers-reduced-motion: reduce)').matches
    icon.btn.scrollIntoView({ block: 'center', behavior: smooth ? 'smooth' : 'auto' })
  }

  let timer
  const reset = () => { input.value = ''; group.value = ''; apply() }
  group.addEventListener('change', apply)
  input.addEventListener('input', apply)
  input.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && input.value) { e.preventDefault(); input.value = ''; apply() }
    if (e.key === 'Enter' && visible.length === 1) show(visible[0])
  })
  clear.addEventListener('click', () => { input.value = ''; apply(); input.focus() })
  $('.reset').addEventListener('click', () => { reset(); input.focus() })
  grid.addEventListener('click', (e) => {
    const tile = e.target.closest('.tile')
    if (tile) show(icons[tile.dataset.n])
  })
  dice.addEventListener('click', () => {
    if (!visible.length) reset()
    const pick = random()
    dice.classList.add('rolling')
    clearTimeout(timer)
    timer = setTimeout(() => dice.classList.remove('rolling'), 400)
    highlight(pick)
    show(pick)
  })
  dialog.querySelector('.prev').addEventListener('click', () => step(-1))
  dialog.querySelector('.next').addEventListener('click', () => step(1))
  dialog.querySelector('.again').addEventListener('click', () => show(random()))
  dialog.addEventListener('keydown', (e) => {
    if (e.key === 'ArrowLeft') { e.preventDefault(); step(-1) }
    if (e.key === 'ArrowRight') { e.preventDefault(); step(1) }
  })
  dialog.addEventListener('click', (e) => {
    if (e.target !== dialog) return
    const r = dialog.getBoundingClientRect()
    if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom) dialog.close()
  })
  dialog.addEventListener('close', () => { const icon = visible[current]; if (icon) icon.btn.focus() })
  document.addEventListener('keydown', (e) => {
    if (e.key === '/' && !dialog.open && document.activeElement !== input && !e.metaKey && !e.ctrlKey) {
      e.preventDefault(); input.focus(); input.select()
    }
  })

  input.value = params.get('q') || ''
  apply()
})()
