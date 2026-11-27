import clsx from 'clsx'
import { useState } from 'react'
import { useTranslate } from '../../i18n/index.js'
import { IconCheckOutline16 } from '../base/icons.js'
import { describeBackupError, exportSessions } from '../../services/chat/backup.js'
import { useChatStore } from '../../services/chat/store.js'
import { downloadBlob } from '../../utils/download.js'
import { Button } from '../base/Button.js'
import { Modal } from '../base/Modal.js'
import { showToast } from '../base/toastState.js'
import styles from './Settings.module.css'

/** 数据管理里的选择性导出：勾选会话后导出为可再导入的 ZIP */
export const ExportPicker = ({
  onClose,
  onExported,
}: {
  onClose: () => void
  onExported: (count: number) => void
}) => {
  const t = useTranslate()
  const sessions = useChatStore((state) => state.sessions)
  const [ids, setIds] = useState<string[]>([])
  const [busy, setBusy] = useState(false)
  // 内联搜索：在同一页里按标题过滤会话，不另开弹窗/子页
  const [needle, setNeedle] = useState('')
  const visible = needle.trim()
    ? sessions.filter((session) =>
        (session.title ?? '').toLowerCase().includes(needle.trim().toLowerCase())
      )
    : sessions
  const allSelected = visible.length > 0 && visible.every((session) => ids.includes(session.id))
  const toggle = (id: string) =>
    setIds((previous) =>
      previous.includes(id) ? previous.filter((item) => item !== id) : [...previous, id]
    )

  const confirm = async () => {
    if (ids.length === 0 || busy) {
      return
    }
    setBusy(true)
    try {
      const { name, blob } = await exportSessions(ids)
      downloadBlob(name, blob)
      onExported(ids.length)
      onClose()
    } catch (error) {
      showToast({ key: 'historyExportFailed', params: { message: describeBackupError(error) } })
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={t('exportPickerTitle')}
      className={styles.picker}
      onClose={() => {
        if (!busy) {
          onClose()
        }
      }}
      footer={
        <>
          <Button variant="outlined" size="m" disabled={busy} onClick={onClose}>
            {t('cancel')}
          </Button>
          <Button size="m" disabled={ids.length === 0 || busy} onClick={() => void confirm()}>
            {t('exportSelected')}
          </Button>
        </>
      }
    >
      <input
        className={styles.pickerSearch}
        value={needle}
        placeholder={t('searchConversations')}
        aria-label={t('searchConversations')}
        onChange={(event) => setNeedle(event.target.value)}
      />
      <button
        type="button"
        className={styles.pickerAll}
        onClick={() => setIds(allSelected ? [] : visible.map((session) => session.id))}
      >
        <span className={clsx(styles.check, allSelected && styles.checkOn)}>
          <IconCheckOutline16 />
        </span>
        {allSelected ? t('deselectAll') : t('selectAll')}
      </button>
      <div className={styles.pickerList}>
        {visible.map((session) => (
          <button
            key={session.id}
            type="button"
            className={clsx(styles.pickerItem, ids.includes(session.id) && styles.pickerItemOn)}
            onClick={() => toggle(session.id)}
          >
            <span className={clsx(styles.check, ids.includes(session.id) && styles.checkOn)}>
              <IconCheckOutline16 />
            </span>
            <span className={styles.pickerTitle}>{session.title || t('untitledChat')}</span>
          </button>
        ))}
      </div>
    </Modal>
  )
}
