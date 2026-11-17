import clsx from 'clsx'
import { useEffect, useRef, useState, type ChangeEvent } from 'react'
import { pushEscLayer } from '../../app/shortcuts.js'
import { useTranslate } from '../../i18n/index.js'
import { ACCEPT } from '../../services/attachments.js'
import { addDraftFiles, getDraft, removeDraftAttachment } from '../../services/chat/drafts.js'
import { listRecentImages, type RecentImage } from '../../services/chat/recentImages.js'
import { useChatStore } from '../../services/chat/store.js'
import { useSettings } from '../../services/settings.js'
import {
  IconAlbumOutline20,
  IconCameraOutline20,
  IconCheckOutline16,
  IconCloseOutline16,
  IconPaperclipOutline16,
} from '../base/icons.js'
import { showToast } from '../base/toastState.js'
import { ensureApiKey } from '../settings/settingsDialogState.js'
import { usePresence } from '../base/usePresence.js'
import styles from './ChatInput.module.css'

type RecentThumb = RecentImage & { url: string }

/** 移动端附件面板：输入框下方的一片区域，最近图片（预览/勾选）+ 三张入口卡片 */
export const AttachPanel = ({
  open,
  sessionId,
  onPick,
  onClose,
}: {
  open: boolean
  sessionId: string | null
  onPick: (files: File[]) => void
  onClose: () => void
}) => {
  const t = useTranslate()
  const { mounted, exiting } = usePresence(open, 180)
  const [recent, setRecent] = useState<RecentThumb[]>([])
  /** 最近图片 id → 草稿附件 id：勾选即加入输入框，取消勾选即移除 */
  const [selected, setSelected] = useState<Record<string, string>>({})
  const [preview, setPreview] = useState<RecentThumb | null>(null)
  const cameraRef = useRef<HTMLInputElement>(null)
  const albumRef = useRef<HTMLInputElement>(null)
  const filesRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    if (!mounted) {
      return
    }
    let cancelled = false
    const urls: string[] = []
    listRecentImages(8)
      .then((images) => {
        if (cancelled) {
          return
        }
        const thumbs = images.map((image) => {
          const url = URL.createObjectURL(image.blob)
          urls.push(url)
          return { ...image, url }
        })
        setRecent(thumbs)
        // 已在输入框里的同名同大小图片保持勾选态
        const initial: Record<string, string> = {}
        for (const attachment of getDraft(sessionId).attachments) {
          const match = thumbs.find(
            (item) => item.name === attachment.file.name && item.blob.size === attachment.file.size
          )
          if (match) {
            initial[match.id] = attachment.id
          }
        }
        setSelected(initial)
      })
      .catch(() => {})
    return () => {
      cancelled = true
      urls.forEach((url) => URL.revokeObjectURL(url))
      setRecent([])
      setSelected({})
      setPreview(null)
    }
  }, [mounted, sessionId])

  useEffect(() => {
    if (!preview) {
      return
    }
    return pushEscLayer(() => {
      setPreview(null)
      return true
    })
  }, [preview])

  const pick = (files: File[]) => {
    if (files.length > 0) {
      onPick(files)
    }
    onClose()
  }
  const change = (event: ChangeEvent<HTMLInputElement>) => {
    pick(Array.from(event.target.files ?? []))
    event.target.value = ''
  }
  const toggleRecent = (item: RecentThumb) => {
    const attachedId = selected[item.id]
    if (attachedId) {
      removeDraftAttachment(sessionId, attachedId)
      setSelected((previous) =>
        Object.fromEntries(Object.entries(previous).filter(([key]) => key !== item.id))
      )
      return
    }
    if (useChatStore.getState().importingHistory || !ensureApiKey()) {
      return
    }
    const before = getDraft(sessionId).attachments.length
    const error = addDraftFiles(
      sessionId,
      [new File([item.blob], item.name, { type: item.blob.type })],
      useSettings.getState().apiKey ?? ''
    )
    if (error) {
      showToast(error)
      return
    }
    const added = getDraft(sessionId).attachments[before]
    if (added) {
      setSelected((previous) => ({ ...previous, [item.id]: added.id }))
    }
  }

  return (
    <div className={clsx(styles.attachSlot, open && styles.attachSlotOpen)}>
      <div className={styles.attachSlotInner}>
        {mounted ? (
          <div className={clsx(styles.attachPanel, exiting && styles.attachPanelExit)}>
            {recent.length > 0 ? (
              <div className={styles.recentRow}>
                {recent.map((item) => (
                  <div key={item.id} className={styles.recentThumb}>
                    <button
                      type="button"
                      className={styles.recentImage}
                      aria-label={item.name}
                      onClick={() => setPreview(item)}
                    >
                      <img src={item.url} alt={item.name} />
                    </button>
                    <button
                      type="button"
                      className={clsx(
                        styles.recentCheck,
                        selected[item.id] && styles.recentCheckOn
                      )}
                      aria-pressed={!!selected[item.id]}
                      aria-label={t('attachSelectImage')}
                      onClick={() => toggleRecent(item)}
                    >
                      {selected[item.id] ? <IconCheckOutline16 /> : null}
                    </button>
                  </div>
                ))}
              </div>
            ) : null}
            <div className={styles.tiles}>
              <button
                type="button"
                className={styles.tile}
                onClick={() => cameraRef.current?.click()}
              >
                <span className={styles.tileIcon}>
                  <IconCameraOutline20 />
                </span>
                {t('attachCamera')}
              </button>
              <button
                type="button"
                className={styles.tile}
                onClick={() => albumRef.current?.click()}
              >
                <span className={styles.tileIcon}>
                  <IconAlbumOutline20 />
                </span>
                {t('attachAlbum')}
              </button>
              <button
                type="button"
                className={styles.tile}
                onClick={() => filesRef.current?.click()}
              >
                <span className={clsx(styles.tileIcon, styles.tileIconFile)}>
                  <IconPaperclipOutline16 />
                </span>
                {t('attachFiles')}
              </button>
            </div>
            <input
              ref={cameraRef}
              type="file"
              hidden
              accept="image/*"
              capture="environment"
              onChange={change}
            />
            <input ref={albumRef} type="file" hidden multiple accept="image/*" onChange={change} />
            <input ref={filesRef} type="file" hidden multiple accept={ACCEPT} onChange={change} />
            {preview ? (
              <div
                className={styles.preview}
                onClick={(event) => {
                  if (event.target === event.currentTarget) {
                    setPreview(null)
                  }
                }}
              >
                <img className={styles.previewImage} src={preview.url} alt={preview.name} />
                <button
                  type="button"
                  className={styles.previewClose}
                  aria-label={t('close')}
                  onClick={() => setPreview(null)}
                >
                  <IconCloseOutline16 />
                </button>
              </div>
            ) : null}
          </div>
        ) : null}
      </div>
    </div>
  )
}
