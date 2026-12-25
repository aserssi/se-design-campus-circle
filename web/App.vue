<script setup>
import { onMounted, reactive, ref } from 'vue'

const people = ['甲', '乙', '丙', '丁', '戊']
const campuses = ['四平路校区', '嘉定校区', '沪西校区', '沪北校区']
const categories = ['自习/备考', '运动健身', '校园活动', '其他']
const labels = { OPEN: '招募中', ENDED: '已结束', PENDING: '待审批', APPROVED: '已入队',
  EXPIRED: '招募已到期', CLOSED: '已关闭', FULL: '名额已满' }
const status = ref(''), error = ref(''), busy = ref(false), token = ref('')
const actor = ref(Number(sessionStorage.getItem('demoActor') || 1))
const cards = ref([]), mine = ref([]), queue = ref([]), focus = ref(0)
const campus = ref(''), category = ref(''), onlyOpen = ref(true), note = ref('')

function defaultTime() {
  const date = new Date(Date.now() + 8 * 3600000 + 7 * 86400000)
  return date.toISOString().slice(0, 10) + 'T23:59'
}
const form = reactive({ title: '', description: '', campus: campuses[0], category: categories[0],
  capacity: 3, deadline: defaultTime(), shareContact: false })
function fmt(value) {
  return new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', month: 'short', day: 'numeric',
    hour: '2-digit', minute: '2-digit', hourCycle: 'h23' }).format(new Date(value))
}

async function api(path, body) {
  const r = await fetch('/api/v1' + path, {
    method: body === undefined ? 'GET' : 'POST',
    headers: { Authorization: 'Bearer ' + token.value, 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body)
  })
  const data = await r.json()
  if (!r.ok) throw Error(data.message || '请求失败，请刷新重试')
  return data
}
async function perform(task) {
  if (busy.value) return
  busy.value = true
  error.value = status.value = ''
  try { await task() }
  catch (e) { error.value = e.message }
  finally { busy.value = false }
}
async function load() {
  const filters = new URLSearchParams({ onlyOpen: onlyOpen.value })
  if (campus.value) filters.set('campus', campus.value)
  if (category.value) filters.set('category', category.value)
  const [posts, applications] = await Promise.all([
    api('/recruitments?' + filters), api('/me/applications')])
  cards.value = posts
  mine.value = applications
  const selected = posts.find(p => p.id === focus.value)
  if (!selected) focus.value = 0
  queue.value = selected?.ownerNickname === people[actor.value - 1]
    ? await api('/recruitments/' + selected.id + '/applications') : []
}
async function login() {
  token.value = ''
  cards.value = mine.value = queue.value = []
  note.value = form.title = form.description = ''
  focus.value = 0
  const res = await fetch('/demo/session/' + actor.value, {
    method: 'POST', headers: { 'X-Classroom': 'local' } })
  if (!res.ok) throw Error('演示身份不可用，请检查本地演示配置')
  token.value = (await res.json()).token
  sessionStorage.setItem('demoActor', actor.value)
  await load()
}
async function publish() {
  const post = await api('/recruitments', { ...form, deadline: new Date(form.deadline + '+08:00').toISOString() })
  form.title = form.description = campus.value = category.value = ''
  form.deadline = defaultTime()
  focus.value = post.id
  await load()
  status.value = '招募已发布 · #' + post.id
}
async function select(id) {
  focus.value = id === focus.value ? 0 : id
  queue.value = []
  note.value = ''
  await load()
}
async function apply(id) {
  await api('/recruitments/' + id + '/applications', { shareContact: false, note: note.value.trim() || undefined })
  status.value = '申请已提交，等待发起者审批'
  note.value = ''
  await load()
}
async function approve(id, app) {
  try {
    const data = await api('/recruitments/' + id + '/applications/' + app + '/approval', {})
    status.value = '已同意入队 · ' + data.memberCount + '/' + data.capacity
    onlyOpen.value = false
  } finally { await load() }
}
onMounted(() => perform(login))
</script>

<template>
  <header><div class="wrap bar">
    <div class="brand"><span class="mark" aria-hidden="true">◎</span> 校圈 <small>Campus Circle</small></div>
    <label class="actor">演示身份
      <select aria-label="演示身份" v-model.number="actor" :disabled="busy" @change="perform(login)">
        <option v-for="(name,i) in people" :key="name" :value="i+1">学生{{ name }}</option>
      </select>
    </label>
  </div></header>
  <main class="wrap">
    <div class="hero">
      <div><p class="kicker">校园结伴　 /　 01</p>
        <h1>找同伴</h1><p>一起复习、运动，或参加一场校园活动。</p>
      </div>
      <svg viewBox="0 0 320 144" width="320" aria-hidden="true">
        <circle cx="242" cy="52" r="40" fill="#f9bf62"/>
        <path d="M8 141Q93 60 212 115L300 142" fill="#a5d8c0"/>
        <path d="M103 144Q199 70 322 88V144" fill="#6db59d"/>
        <path d="M69 122V61L178 61V122" fill="#fcf5de"/>
        <path d="M54 62L122 32L194 62Z" fill="#276654"/>
        <path d="M80 75v39m20-39v39m47-39v39m20-39v39" stroke="#85b7aa" stroke-width="9"/>
        <path d="M112 122V93a11 11 0 0 1 22 0V122" fill="#236958"/>
        <path d="M61 125h127M99 26h47" stroke="#205a4b" stroke-width="5"/>
        <path d="M216 42q6-8 14 0q6-8 14 0M169 15q5-7 11 0q5-7 11 0" stroke="#275f51" stroke-width="2" fill="none"/>
        <path d="M125 144Q224 92 322 126V145" fill="#317d67"/>
        <ellipse cx="226" cy="95" rx="15" ry="32" fill="#286953"/><path d="M226 88v44" stroke="#174936" stroke-width="4"/>
      </svg>
    </div>
    <p role="alert" class="message" v-if="error">{{ error }}</p>
    <p role="status" v-if="status" class="message ok">{{ status }}</p>
    <div class="grid">
      <section>
        <div class="bar"><h2>招募广场</h2>
          <button class="link" :disabled="busy" @click="perform(token ? load : login)">刷新结果</button>
        </div>
        <div class="filters">
          <select aria-label="筛选校区" v-model="campus" :disabled="busy" @change="perform(load)">
            <option value="">全部校区</option><option v-for="c in campuses" :key="c">{{ c }}</option>
          </select>
          <select aria-label="筛选分类" v-model="category" :disabled="busy" @change="perform(load)">
            <option value="">全部分类</option><option v-for="c in categories" :key="c">{{ c }}</option>
          </select>
          <label><input type="checkbox" v-model="onlyOpen" :disabled="busy" @change="perform(load)"> 仅看招募中</label>
        </div>
        <p v-if="!cards.length" class="empty">{{ busy ? '正在读取招募…' : '暂无匹配的招募，换个筛选条件或发起一条吧。' }}</p>
        <article v-for="p in cards" :key="p.id" class="post">
          <div class="bar"><span class="tag">{{ p.category }}</span><small>#{{ p.id }} · {{ p.ownerNickname }}发起</small></div>
          <h3>{{ p.title }}</h3>
          <p>{{ p.description }}</p>
          <p class="meta">{{ p.campus }} · {{ fmt(p.deadline) }} 截止</p>
          <div class="bar">
            <strong>{{ p.memberCount }}/{{ p.capacity }}　{{ labels[p.status] }}</strong>
            <button class="soft" :disabled="busy" @click="perform(() => select(p.id))">{{ focus === p.id ? '收起' : p.ownerNickname === people[actor-1] ? '管理申请' : '查看招募' }}</button>
          </div>
          <div class="detail" v-if="focus === p.id">
            <template v-if="p.ownerNickname === people[actor-1]">
              <small v-if="!queue.length">还没有申请</small>
              <div v-for="a in queue" :key="a.applicationId" class="bar row">
                <span>学生{{ a.applicantNickname }} · {{ a.note || '未填写附言' }}</span>
                <button v-if="a.status === 'PENDING'" :disabled="busy" @click="perform(() => approve(p.id,a.applicationId))">同意入队</button>
                <strong v-else>{{ labels[a.status] }}</strong>
              </div>
            </template>
            <strong v-else-if="mine.some(a => a.recruitmentId === p.id)">我的申请 · {{ labels[mine.find(a => a.recruitmentId === p.id).status] }}</strong>
            <form v-else-if="p.status === 'OPEN'" @submit.prevent="perform(() => apply(p.id))">
              <label>申请附言（选填）<input v-model="note" maxlength="300" placeholder="例如，周三下午有空"></label>
              <button :disabled="busy">提交申请</button>
            </form>
            <span v-else>{{ p.endReason || labels[p.status] }}</span>
          </div>
        </article>
        <h2 class="mine">我的申请</h2>
        <div v-for="a in mine" :key="a.applicationId" class="bar row">
          <span>#{{ a.recruitmentId }}　{{ cards.find(p => p.id === a.recruitmentId)?.title || '结伴招募' }}</span>
          <strong>{{ labels[a.status] }}</strong>
        </div>
        <small v-if="!mine.length">你还没有提交过申请。</small>
      </section>
      <aside><form @submit.prevent="perform(publish)">
        <h2>发起招募</h2>
        <label>主题<input v-model.trim="form.title" required maxlength="120" placeholder="例如，高数期末复习"></label>
        <div class="pair">
          <label>校区<select v-model="form.campus"><option v-for="c in campuses" :key="c">{{ c }}</option></select></label>
          <label>分类<select v-model="form.category"><option v-for="c in categories" :key="c">{{ c }}</option></select></label>
        </div>
        <label>活动描述<textarea v-model.trim="form.description" rows="3" required placeholder="时间、地点与计划"></textarea></label>
        <label>目标人数（含自己）<input type="number" min="2" max="65535" required v-model.number="form.capacity"></label>
        <label>截止时间（北京时间）<input type="datetime-local" required v-model="form.deadline"></label>
        <small>课堂演示仅使用虚构数据，请勿填写联系方式。</small>
        <button :disabled="busy || !token">发布招募</button>
      </form></aside>
    </div>
  </main>
</template>
