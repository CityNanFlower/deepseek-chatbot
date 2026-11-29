import { useEffect, useRef, useState, type KeyboardEvent, type TouchEvent } from 'react'
import clsx from 'clsx'
import { useIsMobile } from '../../app/viewport.js'
import { useTranslate } from '../../i18n/index.js'
import {
  deletePreset as removePreset,
  savePreset,
  usePresets,
  type Preset,
} from '../../services/chat/presets.js'
import { haptic } from '../../services/haptics.js'
import { Button } from '../base/Button.js'
import { IconButton } from '../base/IconButton.js'
import {
  IconChevronRightOutline14,
  IconCopyOutline16,
  IconEditOutline16,
  IconEllipsisOutline16,
  IconTrashOutline16,
} from '../base/icons.js'
import { Menu } from '../base/Menu.js'
import { Modal } from '../base/Modal.js'
import { useSettingsBack } from './settingsBackState.js'
import styles from './Settings.module.css'

/** 个性化组入口：桌面为设置内子页面，移动端为整页卡片 */
export const PresetManager = ({ onOpen }: { onOpen: () => void }) => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  if (isMobile) {
    return (
      <button type="button" className={styles.mRow} onClick={onOpen}>
        <span className={styles.mRowLabel}>{t('settingsPresetManagement')}</span>
        <span className={styles.mChevron}>
          <IconChevronRightOutline14 />
        </span>
      </button>
    )
  }
  return (
    <div className={clsx(styles.cell, styles.row)}>
      <div className={styles.text}>
        <div className={styles.label}>{t('settingsPresetManagement')}</div>
        <div className={styles.description}>{t('settingsPresetDescription')}</div>
      </div>
      <Button variant="outlined" size="m" className={styles.cellButton} onClick={onOpen}>
        {t('view')}
      </Button>
    </div>
  )
}

type EditorState = { mode: 'new' | 'edit'; id?: string; name: string; system: string }

/** 长按判定：与会话列表一致（480ms；移动超过 10px 视为滚动取消） */
const LONG_PRESS_MS = 480
const MOVE_TOLERANCE = 10

/**
 * 预设管理（#4）：内置「大肥鱼」可编辑但不可删除，自建预设可编辑/复制/删除。
 * 交互：
 * - 点击行 / 名称 = 编辑（键盘 Enter/Space 同效）；
 * - 行尾「更多」= 编辑 / 复制新建 / 删除（内置无删除）；
 * - 触屏长按 = 召唤与「更多」相同的菜单（不弹浮窗）；
 * - 删除走确认弹窗；删除只影响之后的新会话，已有会话保留创建时的预设快照。
 * - 编辑器属于设置内一层：挂载期间注册「返回 = 回列表」，双端返回键不会把设置直接退出。
 */
export const PresetManagerView = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const presets = usePresets((state) => state.custom)
  const [editor, setEditor] = useState<EditorState | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<Preset | null>(null)
  const [saving, setSaving] = useState(false)
  const press = useRef<{ timer: number; x: number; y: number; fired: boolean } | null>(null)
  /** 各行「更多」菜单的开关（长按召唤同一个菜单，不另弹浮窗） */
  const menuToggles = useRef(new Map<string, () => void>())
  const setInnerBack = useSettingsBack((state) => state.setInnerBack)

  // 编辑器为设置内的一层：返回键先回列表，而不是退出整个设置
  useEffect(() => {
    setInnerBack(editor ? () => setEditor(null) : null)
    return () => setInnerBack(null)
  }, [editor, setInnerBack])

  const openNew = () => setEditor({ mode: 'new', name: '', system: '' })
  const openEdit = (preset: Preset) =>
    setEditor({ mode: 'edit', id: preset.id, name: preset.name, system: preset.system })
  const openCopy = (preset: Preset) =>
    setEditor({
      mode: 'new',
      name: t('settingsPresetCopyName', { name: preset.name }),
      system: preset.system,
    })

  const cancelPress = () => {
    if (press.current) {
      window.clearTimeout(press.current.timer)
    }
  }

  const startPress = (event: TouchEvent<HTMLDivElement>, preset: Preset) => {
    if (event.touches.length !== 1) {
      return
    }
    cancelPress()
    const touch = event.touches[0]
    press.current = {
      timer: window.setTimeout(() => {
        if (press.current) {
          press.current.fired = true
          haptic('longPress')
          // 与点「更多」同一个菜单（锚在行尾按钮上）
          menuToggles.current.get(preset.id)?.()
        }
      }, LONG_PRESS_MS),
      x: touch.clientX,
      y: touch.clientY,
      fired: false,
    }
  }

  const movePress = (event: TouchEvent<HTMLDivElement>) => {
    if (!press.current || press.current.fired) {
      return
    }
    const touch = event.touches[0]
    if (
      Math.abs(touch.clientX - press.current.x) > MOVE_TOLERANCE ||
      Math.abs(touch.clientY - press.current.y) > MOVE_TOLERANCE
    ) {
      cancelPress()
      press.current = null
    }
  }

  const activateRow = (preset: Preset) => {
    if (press.current?.fired) {
      press.current.fired = false
      return
    }
    openEdit(preset)
  }

  const onRowKey = (event: KeyboardEvent<HTMLDivElement>, preset: Preset) => {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault()
      openEdit(preset)
    }
  }

  if (editor) {
    return (
      <div className={styles.presetEditor}>
        <div className={styles.presetField}>
          <span className={styles.presetFieldLabel}>{t('settingsPresetName')}</span>
          <input
            className={styles.presetInput}
            value={editor.name}
            aria-label={t('settingsPresetName')}
            placeholder={t('settingsPresetNamePlaceholder')}
            onChange={(event) =>
              setEditor((current) => (current ? { ...current, name: event.target.value } : current))
            }
          />
        </div>
        <div className={styles.presetField}>
          <span className={styles.presetFieldLabel}>{t('settingsPresetSystem')}</span>
          <textarea
            className={styles.presetTextarea}
            value={editor.system}
            aria-label={t('settingsPresetSystem')}
            placeholder={t('settingsPresetSystemPlaceholder')}
            rows={isMobile ? 8 : 10}
            onChange={(event) =>
              setEditor((current) =>
                current ? { ...current, system: event.target.value } : current
              )
            }
          />
        </div>
        <div className={styles.presetEditorActions}>
          <Button variant="outlined" size="m" onClick={() => setEditor(null)}>
            {t('cancel')}
          </Button>
          <Button
            variant="primary"
            size="m"
            disabled={saving || !editor.name.trim() || !editor.system.trim()}
            onClick={() => {
              setSaving(true)
              void savePreset({ id: editor.id, name: editor.name, system: editor.system })
                .catch(() => {})
                .finally(() => {
                  setSaving(false)
                  setEditor(null)
                })
            }}
          >
            {t('save')}
          </Button>
        </div>
      </div>
    )
  }

  return (
    <div className={styles.presetList}>
      <div className={styles.presetListHead}>
        <span className={styles.presetListTitle}>{t('settingsPresetManagement')}</span>
        <Button variant="outlined" size="s" onClick={openNew}>
          {t('settingsPresetNew')}
        </Button>
      </div>
      {presets.map((preset) => (
        <div
          key={preset.id}
          className={styles.presetRow}
          role="button"
          tabIndex={0}
          onClick={() => activateRow(preset)}
          onKeyDown={(event) => onRowKey(event, preset)}
          onTouchStart={(event) => startPress(event, preset)}
          onTouchMove={movePress}
          onTouchEnd={cancelPress}
          onTouchCancel={cancelPress}
          onContextMenu={(event) => event.preventDefault()}
        >
          <div className={styles.presetRowMain}>
            <span className={styles.presetName}>{preset.name}</span>
            {preset.builtin ? (
              <span className={styles.presetBadge}>{t('settingsPresetBuiltin')}</span>
            ) : null}
          </div>
          <div onClick={(event) => event.stopPropagation()}>
            <Menu
              options={
                preset.builtin
                  ? [
                      {
                        key: 'edit',
                        label: t('settingsPresetEdit'),
                        icon: <IconEditOutline16 />,
                        onSelect: () => openEdit(preset),
                      },
                      {
                        key: 'copy',
                        label: t('settingsPresetCopy'),
                        icon: <IconCopyOutline16 />,
                        onSelect: () => openCopy(preset),
                      },
                    ]
                  : [
                      {
                        key: 'edit',
                        label: t('settingsPresetEdit'),
                        icon: <IconEditOutline16 />,
                        onSelect: () => openEdit(preset),
                      },
                      {
                        key: 'copy',
                        label: t('settingsPresetCopy'),
                        icon: <IconCopyOutline16 />,
                        onSelect: () => openCopy(preset),
                      },
                      {
                        key: 'delete',
                        label: t('delete'),
                        icon: <IconTrashOutline16 />,
                        danger: true,
                        onSelect: () => setDeleteTarget(preset),
                      },
                    ]
              }
            >
              {({ toggle }) => {
                // 记录每行的菜单开关，触屏长按直接召唤同一个菜单
                menuToggles.current.set(preset.id, toggle)
                return (
                  <IconButton
                    size="m"
                    icon={<IconEllipsisOutline16 />}
                    aria-label={t('more')}
                    onClick={toggle}
                  />
                )
              }}
            </Menu>
          </div>
        </div>
      ))}
      {presets.length === 0 ? (
        <div className={styles.presetEmpty}>{t('settingsPresetEmpty')}</div>
      ) : null}

      {/* 删除确认：弹窗而非行内确认 */}
      <Modal
        open={deleteTarget !== null}
        title={t('settingsPresetDeleteTitle')}
        onClose={() => setDeleteTarget(null)}
      >
        <div className={styles.presetDeleteBody}>
          {deleteTarget ? t('settingsPresetDeleteConfirm', { name: deleteTarget.name }) : null}
        </div>
        <div className={styles.presetDeleteHint}>{t('settingsPresetDeleteHint')}</div>
        <div className={styles.presetDeleteActions}>
          <Button variant="outlined" size="m" onClick={() => setDeleteTarget(null)}>
            {t('cancel')}
          </Button>
          <Button
            variant="dangerOutlined"
            size="m"
            onClick={() => {
              const target = deleteTarget
              setDeleteTarget(null)
              if (target) {
                void removePreset(target.id).catch(() => {})
              }
            }}
          >
            {t('delete')}
          </Button>
        </div>
      </Modal>
    </div>
  )
}
