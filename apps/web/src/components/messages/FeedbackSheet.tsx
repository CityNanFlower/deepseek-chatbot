import { useState } from 'react'
import { useTranslate, type TranslationKey } from '../../i18n/index.js'
import { setDislikeReason } from '../../services/chat/feedback.js'
import { copyText } from '../../utils/clipboard.js'
import { Button } from '../base/Button.js'
import { Modal } from '../base/Modal.js'
import { showToast } from '../base/toastState.js'
import styles from './FeedbackSheet.module.css'

const RATE_REASONS: TranslationKey[] = [
  'feedbackReasonInaccurate',
  'feedbackReasonIrrelevant',
  'feedbackReasonIncomplete',
  'feedbackReasonFormat',
  'feedbackReasonOther',
]

const REPORT_REASONS: TranslationKey[] = [
  'reportReasonIllegal',
  'reportReasonHarmful',
  'reportReasonPrivacy',
  'reportReasonFalse',
  'reportReasonOther',
]

/**
 * 不喜欢原因 / 举报回答：
 * - 不喜欢原因只存本机，并累计进当前会话后续请求的 system（真正影响回答）；
 * - 举报不做假提交：选择原因后复制完整材料（模型/时间/原因/原文），由用户自行发送。
 */
export const FeedbackSheet = ({
  open,
  messageId,
  sessionId,
  model,
  createdAt,
  text,
  onClose,
}: {
  open: boolean
  messageId: string
  sessionId: string
  model: string
  createdAt: number
  text: string
  onClose: () => void
}) => {
  const t = useTranslate()
  const [mode, setMode] = useState<'rate' | 'report'>('rate')
  const [reason, setReason] = useState<TranslationKey | null>(null)
  const [detail, setDetail] = useState('')

  const close = () => {
    setMode('rate')
    setReason(null)
    setDetail('')
    onClose()
  }

  const submitRate = () => {
    if (!reason) {
      showToast({ key: 'feedbackReasonRequired' })
      return
    }
    setDislikeReason(messageId, sessionId, t(reason))
    showToast({ key: 'feedbackRecordedDislike' })
    close()
  }

  const submitReport = async () => {
    if (!reason) {
      showToast({ key: 'feedbackReasonRequired' })
      return
    }
    const material = [
      t('reportMaterialHeader'),
      `${t('reportMaterialTime')}${new Date(createdAt).toLocaleString()}`,
      `${t('reportMaterialModel')}${model}`,
      `${t('reportMaterialReason')}${t(reason)}`,
      detail.trim() ? `${t('reportMaterialDetail')}${detail.trim()}` : '',
      '',
      t('reportMaterialOriginal'),
      text,
    ]
      .filter(Boolean)
      .join('\n')
    if (await copyText(material)) {
      showToast({ key: 'reportMaterialCopied' })
      close()
    } else {
      showToast({ key: 'copyFailed', type: 'error' })
    }
  }

  return (
    <Modal
      open={open}
      title={t(mode === 'rate' ? 'feedbackDislikeTitle' : 'reportTitle')}
      closable
      onClose={close}
      footer={
        <>
          <button
            type="button"
            className={styles.reportLink}
            onClick={() => {
              setReason(null)
              setMode(mode === 'rate' ? 'report' : 'rate')
            }}
          >
            {t(mode === 'rate' ? 'reportAnswer' : 'feedbackBackToReasons')}
          </button>
          <span className={styles.grow} />
          <Button variant="outlined" onClick={close}>
            {t('cancel')}
          </Button>
          <Button
            variant={mode === 'report' ? 'danger' : 'primary'}
            onClick={() => void (mode === 'rate' ? submitRate() : submitReport())}
          >
            {t(mode === 'rate' ? 'feedbackSubmit' : 'reportCopyMaterial')}
          </Button>
        </>
      }
    >
      <div className={styles.body}>
        <div className={styles.hint}>
          {t(mode === 'rate' ? 'feedbackDislikeHint' : 'reportHint')}
        </div>
        <div className={styles.chips}>
          {(mode === 'rate' ? RATE_REASONS : REPORT_REASONS).map((key) => (
            <button
              key={key}
              type="button"
              className={styles.chip}
              aria-pressed={reason === key}
              onClick={() => setReason(key)}
            >
              {t(key)}
            </button>
          ))}
        </div>
        {mode === 'report' ? (
          <textarea
            className={styles.detail}
            value={detail}
            placeholder={t('reportDetailPlaceholder')}
            maxLength={500}
            onChange={(event) => setDetail(event.target.value)}
          />
        ) : null}
      </div>
    </Modal>
  )
}
