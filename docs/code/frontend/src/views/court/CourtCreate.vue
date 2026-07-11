<template>
  <main class="court-create">
    <section class="cc-hero">
      <PageBackButton />
      <p class="cc-kicker">BANGBOO COURT</p>
      <h1>发起小法庭</h1>
      <p>基于已有契约提交纠纷陈述，智能布草稿可在这里核对后提交。</p>
    </section>

    <section class="cc-card">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="契约 ID" prop="contractId">
          <el-input-number v-model="form.contractId" :min="1" />
        </el-form-item>
        <el-form-item label="纠纷类型" prop="type">
          <el-select v-model="form.type">
            <el-option v-for="(name, key) in CourtCaseTypeName" :key="key" :label="name" :value="key" />
          </el-select>
        </el-form-item>
        <el-form-item label="案件标题" prop="caseTitle">
          <el-input v-model="form.caseTitle" maxlength="120" show-word-limit />
        </el-form-item>
        <el-form-item label="纠纷陈述" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="8" maxlength="1000" show-word-limit />
        </el-form-item>
        <el-form-item label="联系方式（可选）">
          <el-input v-model="form.contact" maxlength="200" />
        </el-form-item>
        <div class="cc-actions">
          <button class="zz-btn zz-btn--accent" type="button" :disabled="submitting" @click="submit">
            {{ submitting ? '提交中…' : '确认发起小法庭' }}
          </button>
        </div>
      </el-form>
    </section>
  </main>
</template>

<script setup lang="ts">
import { computed, reactive, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { courtApi } from '@/api/court'
import { CourtCaseType, CourtCaseTypeName } from '@/types/enums'
import type { CreateCourtCaseRequest } from '@/types/court'
import PageBackButton from '@/components/common/PageBackButton.vue'

const route = useRoute()
const router = useRouter()
const formRef = ref<FormInstance>()
const submitting = ref(false)
const bangbooDraftId = computed(() => String(route.query.bangbooDraft || ''))

const form = reactive<CreateCourtCaseRequest>({
  contractId: Number(route.query.contractId || 0),
  type: CourtCaseType.PERFORMANCE_DISPUTE,
  caseTitle: '',
  content: '',
  contact: '',
})

const rules: FormRules = {
  contractId: [{ required: true, message: '请输入契约 ID', trigger: 'blur' }],
  type: [{ required: true, message: '请选择纠纷类型', trigger: 'change' }],
  caseTitle: [{ required: true, message: '请输入案件标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入纠纷陈述', trigger: 'blur' }],
}

function loadBangbooDraft() {
  if (!bangbooDraftId.value) return
  const raw = sessionStorage.getItem(`bangboo:courtDraft:${bangbooDraftId.value}`)
  if (!raw) return
  try {
    const draft = JSON.parse(raw) as Partial<CreateCourtCaseRequest>
    if (draft.contractId) form.contractId = draft.contractId
    if (draft.type && draft.type in CourtCaseTypeName) form.type = draft.type
    if (draft.caseTitle) form.caseTitle = draft.caseTitle
    if (draft.content) form.content = draft.content
    if (draft.contact) form.contact = draft.contact
    ElMessage.success('已载入智能布小法庭草稿')
  } catch {
    ElMessage.warning('智能布草稿读取失败，请手动填写')
  }
}

async function submit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  try {
    await ElMessageBox.confirm('确认基于该契约发起小法庭案件？', '发起确认', {
      confirmButtonText: '确认发起',
      cancelButtonText: '再检查一下',
      type: 'warning',
    })
    submitting.value = true
    const res = await courtApi.create({ ...form })
    if (bangbooDraftId.value) sessionStorage.removeItem(`bangboo:courtDraft:${bangbooDraftId.value}`)
    ElMessage.success('小法庭案件已发起')
    router.push(`/court/${res.id}`)
  } catch {
    // 用户取消或拦截器已提示
  } finally {
    submitting.value = false
  }
}

onMounted(loadBangbooDraft)
</script>

<style scoped>
.court-create {
  min-height: 100vh;
  background: var(--bg-page);
  color: var(--ink);
}

.cc-hero {
  padding: 44px min(6vw, 72px) 28px;
  background: var(--bg-base);
  color: var(--text-white);
}

.cc-kicker {
  color: var(--lime);
  font-family: var(--font-display);
  letter-spacing: 2px;
  font-weight: 900;
}

.cc-hero h1 {
  margin: 8px 0;
  font-family: var(--font-display);
  font-size: clamp(32px, 6vw, 64px);
}

.cc-card {
  width: min(920px, calc(100% - 32px));
  margin: 28px auto 60px;
  padding: 28px;
  background: var(--bg-card);
  border: 3px solid var(--border-hard);
  box-shadow: 8px 8px 0 #000;
  clip-path: polygon(18px 0, 100% 0, 100% calc(100% - 18px), calc(100% - 18px) 100%, 0 100%, 0 18px);
}

.cc-actions {
  display: flex;
  justify-content: flex-end;
}
</style>
