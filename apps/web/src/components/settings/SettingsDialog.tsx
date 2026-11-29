import clsx from 'clsx'
import { useEffect, useRef, useState, type ReactNode } from 'react'
import {
  IconBackOutline20,
  IconCameraOutline20,
  IconChevronRightOutline14,
  IconCloseOutline16,
  IconDarkOutline16,
  IconDataOutline16,
  IconDownloadOutline16,
  IconFollowsystemOutline16,
  IconLightOutline16,
  IconRightUpOutline14,
  IconSettingsOutline16,
  IconAgreementOutline16,
  IconSlidersOutline16,
  IconUploadOutline14,
  IconUserOutline16,
  IconWrenchOutline16,
} from '../base/icons.js'
import {
  ApiError,
  fetchAccountBalance,
  type AccountBalance,
  type BalanceInfo,
} from '../../services/api/client.js'
import {
  BackupError,
  clearHistory,
  exportHistory,
  importHistory,
} from '../../services/chat/backup.js'
import { useIsCompact, useIsMobile } from '../../app/viewport.js'
import { useChatStore } from '../../services/chat/store.js'
import { downloadBlob } from '../../utils/download.js'
import { regionCodes, getRegionName, provinces } from '../../services/location.js'
import {
  isChineseBrowser,
  setAvatar,
  setDefaultModeId,
  setShowModeSelector,
  setThinkingAutoCollapse,
  setLocale,
  setLocation,
  setThemePreference,
  setTtsVoice,
  setUserName,
  useSettings,
  type LocaleSetting,
  type ThemePreference,
} from '../../services/settings.js'
import { MODE_PROFILES, type ModeId } from '../../modes/modes.js'
import {
  effectiveLocale,
  useTranslate,
  type TranslationKey,
  type TranslationMessage,
} from '../../i18n/index.js'
import { Button } from '../base/Button.js'
import { IconButton } from '../base/IconButton.js'
import { Modal } from '../base/Modal.js'
import { Select } from '../base/Select.js'
import { Switch } from '../base/Switch.js'
import { showToast } from '../base/toastState.js'
import { usePresence } from '../base/usePresence.js'
import { ApiKeyField, useApiKeyEditor } from './ApiKeyField.js'
import { ContextManager } from './ContextManager.js'
import { ExportPicker } from './ExportPicker.js'
import { PresetManager, PresetManagerView } from './PresetManager.js'
import { SharedSessions, SharedSessionsView } from './SharedSessions.js'
import { getInnerBack } from './settingsBackState.js'
import { closeSettings, useSettingsDialog, type SettingsSection } from './settingsDialogState.js'
import { closeMobileSider } from '../sider/mobileSiderState.js'
import styles from './Settings.module.css'

/**
 * 设置弹窗：分「通用设置」（主题、语言、朗读音色、位置）与「数据管理」（API Key、导入、导出、删除）。
 * 桌面端为居中弹窗、左侧导航；移动端为底部弹层、导航横排在内容上方
 */
export const SettingsDialog = () => {
  const open = useSettingsDialog((state) => state.open)
  const { mounted, exiting } = usePresence(open, 220)
  return mounted ? <SettingsContent exiting={exiting} /> : null
}

/** 宽屏导航：六项（官方三项在前 + 服务协议 + 个性预设 + 开发工具） */
const sections: { value: SettingsSection; label: TranslationKey; icon: ReactNode }[] = [
  {
    value: 'general',
    label: 'settingDialogAsideGeneralOptionLabel',
    icon: <IconSettingsOutline16 />,
  },
  {
    value: 'account',
    label: 'settingsAccountManagement',
    icon: <IconUserOutline16 />,
  },
  { value: 'data', label: 'settingDialogAsideDataOptionLabel', icon: <IconDataOutline16 /> },
  {
    value: 'agreement',
    label: 'settingsAboutAgreement',
    icon: <IconAgreementOutline16 />,
  },
  {
    value: 'personalize',
    label: 'settingDialogAsidePersonalizeLabel',
    icon: <IconSlidersOutline16 />,
  },
  {
    value: 'developer',
    label: 'settingDialogAsideDeveloperLabel',
    icon: <IconWrenchOutline16 />,
  },
]

const SettingsContent = ({ exiting }: { exiting: boolean }) => {
  const t = useTranslate()
  const isCompact = useIsCompact()
  const navRef = useRef<HTMLDivElement>(null)
  // 打开时按调用方指定的分组选中，之后在弹窗内切换
  const [section, setSection] = useState(() => useSettingsDialog.getState().section)
  // 分享记录为设置内子页面：桌面换弹窗视图、移动端换整页，不另开浮窗
  const [sharedView, setSharedView] = useState(false)
  // 预设管理同样是设置内子页面（#4）
  const [presetView, setPresetView] = useState(false)
  // 切换分组不丢失正在输入的 API Key 与导入状态
  const apiKeyEditor = useApiKeyEditor()
  const historyImport = useHistoryImport()
  const historyDelete = useHistoryDelete()
  const replacingHistory = useChatStore((state) => state.importingHistory)
  const historyBusy = historyImport.busy || historyDelete.busy || replacingHistory
  const close = () => {
    if (!historyDelete.busy) {
      closeSettings()
      // 返回直接落到对话页：设置关闭时收起 underneath 的边栏
      closeMobileSider()
    }
  }
  /**
   * 返回上一级（双端返回键与 Esc 共用同一套层级）：
   * 最内层（预设编辑器等）→ 子页父级 → 根页关闭。
   */
  const backOneLevel = () => {
    const inner = getInnerBack()
    if (inner) {
      inner()
      return
    }
    if (sharedView) {
      setSharedView(false)
      return
    }
    if (presetView) {
      setPresetView(false)
      return
    }
    close()
  }
  const navigation = (
    <div ref={navRef} role="tablist" className={styles.navigation}>
      {sections.map((item) => (
        <button
          key={item.value}
          type="button"
          role="tab"
          aria-selected={section === item.value}
          className={clsx(styles.navItem, section === item.value && styles.navItemActive)}
          onClick={() => setSection(item.value)}
        >
          {item.icon}
          {t(item.label)}
        </button>
      ))}
    </div>
  )
  const navigationBlock = isCompact ? (
    <div className={styles.tabsRow}>
      {navigation}
      <button
        type="button"
        className={styles.tabsMore}
        aria-label={t('more')}
        onClick={() => navRef.current?.scrollBy({ left: 180, behavior: 'smooth' })}
      >
        <IconChevronRightOutline14 />
      </button>
    </div>
  ) : (
    navigation
  )
  const body = sharedView ? (
    <SharedSessionsView />
  ) : presetView ? (
    <PresetManagerView />
  ) : (
    <>
      {navigationBlock}
      <div role="tabpanel" className={styles.content}>
        {section === 'account' ? (
          <>
            <AvatarSetting />
            <UserNameSetting />
            <PlatformLinkRow label={t('settingsMoreAccount')} path={PLATFORM_LINKS.account} />
            <ApiKeyField editor={apiKeyEditor} />
            <BalanceSetting />
            <div className={styles.groupNote}>{t('settingsAccountSyncNote')}</div>
          </>
        ) : section === 'personalize' ? (
          <>
            <ThinkingCollapseSetting />
            <DefaultModeSetting />
            <PresetManager onOpen={() => setPresetView(true)} />
          </>
        ) : section === 'general' ? (
          <>
            <ThemeSetting />
            <LocaleSetting />
            <TtsVoiceSetting />
            <LocationSetting />
          </>
        ) : section === 'data' ? (
          <>
            <ImportHistory historyImport={historyImport} disabled={historyBusy} />
            <ExportHistory disabled={historyBusy} />
            <SharedSessions onOpen={() => setSharedView(true)} />
            <SettingCell
              label={t('deleteAllSessions')}
              status={null}
              action={
                <Button
                  variant="dangerOutlined"
                  size="m"
                  className={styles.cellButton}
                  disabled={historyBusy}
                  onClick={historyDelete.open}
                >
                  {t('delete')}
                </Button>
              }
            />
          </>
        ) : section === 'developer' ? (
          <ContextManager />
        ) : (
          <AgreementPage />
        )}
      </div>
    </>
  )
  const subOpen = sharedView || presetView
  const modalTitle = subOpen ? (
    <span className={styles.subTitleWrap}>
      <IconButton
        size="xs"
        tone="primary"
        icon={<IconBackOutline20 />}
        aria-label={t('back')}
        onClick={backOneLevel}
      />
      {sharedView ? t('sharedSessions') : t('settingsPresetManagement')}
    </span>
  ) : (
    t('settingsDialogTitle')
  )
  const modalMainClass = subOpen ? styles.subMain : styles.dialogMain
  if (isCompact) {
    return (
      <>
        <Modal
          open={!exiting}
          title={modalTitle}
          closable
          className={clsx(styles.dialog, styles.dialogCompact)}
          mainClassName={modalMainClass}
          onClose={close}
          onEscape={backOneLevel}
        >
          {body}
        </Modal>
        <ImportConfirm open={historyImport.file !== null} historyImport={historyImport} />
        <DeleteAllConfirm open={historyDelete.opened} historyDelete={historyDelete} />
      </>
    )
  }
  return (
    <>
        <Modal
          open={!exiting}
          title={
            sharedView || presetView ? (
              <span className={styles.subTitleWrap}>
                <IconButton
                  size="xs"
                  tone="primary"
                  icon={<IconBackOutline20 />}
                  aria-label={t('back')}
                  onClick={backOneLevel}
                />
                {sharedView ? t('sharedSessions') : t('settingsPresetManagement')}
              </span>
            ) : (
              t('settingsDialogTitle')
            )
          }
          closable
          className={styles.dialog}
          mainClassName={sharedView || presetView ? styles.subMain : styles.dialogMain}
          onClose={close}
          onEscape={backOneLevel}
        >
          {body}
      </Modal>
      <ImportConfirm open={historyImport.file !== null} historyImport={historyImport} />
      <DeleteAllConfirm open={historyDelete.opened} historyDelete={historyDelete} />
    </>
  )
}

/** ===== 服务协议 / 未成年人模式 / 帮助与反馈 ===== */

/** DeepSeek 官方协议：只列用户协议与隐私政策，新标签打开，不复制正文 */
const OFFICIAL_AGREEMENTS: { labelKey: TranslationKey; url: string }[] = [
  {
    labelKey: 'agreementOfficialUser',
    url: 'https://cdn.deepseek.com/policies/zh-CN/deepseek-terms-of-use.html',
  },
  {
    labelKey: 'agreementOfficialPrivacy',
    url: 'https://cdn.deepseek.com/policies/zh-CN/deepseek-privacy-policy.html',
  },
]

/** 服务协议子页：官方用户协议 + 隐私政策 */
const AgreementPage = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const open = (url: string) => window.open(url, '_blank', 'noopener,noreferrer')
  return (
    <>
      <div className={styles.groupNote}>{t('agreementOfficialHint')}</div>
      {OFFICIAL_AGREEMENTS.map((item) =>
        isMobile ? (
          <button
            key={item.url}
            type="button"
            className={styles.mRow}
            onClick={() => open(item.url)}
          >
            <span className={styles.mRowLabel}>{t(item.labelKey)}</span>
            <span className={styles.mRowValue}>{t('settingsView')}</span>
            <span className={clsx(styles.mChevron, styles.goChevron)}>
              <IconRightUpOutline14 />
            </span>
          </button>
        ) : (
          <SettingCell
            key={item.url}
            label={t(item.labelKey)}
            status={null}
            action={
              <Button variant="outlined" size="m" onClick={() => open(item.url)}>
                {t('settingsView')}
              </Button>
            }
          />
        )
      )}
    </>
  )
}

const DeleteAllConfirm = ({
  open,
  historyDelete,
}: {
  open: boolean
  historyDelete: ReturnType<typeof useHistoryDelete>
}) => {
  const t = useTranslate()
  return (
    <Modal
      open={open}
      title={t('deleteAllSessionsModalTitle')}
      className={styles.deleteConfirm}
      onClose={historyDelete.cancel}
      footer={
        <div className={styles.deleteActions} aria-busy={historyDelete.busy}>
          <Button
            variant="outlined"
            autoFocus
            disabled={historyDelete.busy}
            onClick={historyDelete.cancel}
          >
            {t('cancel')}
          </Button>
          <Button
            variant="danger"
            disabled={historyDelete.busy}
            onClick={() => void historyDelete.confirm()}
          >
            {t(historyDelete.busy ? 'historyDeleting' : 'deleteAllSessions')}
          </Button>
        </div>
      }
    >
      {t('deleteAllSessionsModalDescription')}
    </Modal>
  )
}

const useHistoryDelete = () => {
  const [opened, setOpened] = useState(false)
  const [busy, setBusy] = useState(false)
  const deleting = useRef(false)

  const confirm = async () => {
    if (deleting.current) {
      return
    }
    deleting.current = true
    setBusy(true)
    try {
      await clearHistory()
      setOpened(false)
      showToast({ key: 'historyDeleted' })
    } catch {
      showToast({ key: 'historyDeleteFailed', type: 'error' })
    } finally {
      deleting.current = false
      setBusy(false)
    }
  }

  return {
    opened,
    busy,
    open: () => setOpened(true),
    cancel: () => {
      if (!deleting.current) {
        setOpened(false)
      }
    },
    confirm,
  }
}

const LocationSetting = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const locale = effectiveLocale(useSettings((state) => state.locale))
  const location = useSettings((state) => state.location)
  const province =
    location?.region === 'CN'
      ? provinces.find((item) => item.code === location.province)
      : undefined

  const selectors = (
    <div className={styles.locationSelectors}>
      {isChineseBrowser() ? (
        <>
          <Select
            ariaLabel={t('settingsLocationProvince')}
            className={styles.provinceSelect}
            value={province?.code ?? ''}
            placeholder={t('settingsLocationProvince')}
            options={provinces.map((item) => ({ value: item.code, label: item.name }))}
            onChange={(value) => {
              if (value !== province?.code) {
                setLocation({ region: 'CN', province: value })
              }
            }}
          />
          <Select
            ariaLabel={t('settingsLocationCity')}
            className={styles.citySelect}
            value={province ? (location?.city ?? '') : ''}
            disabled={!province?.cities.length}
            placeholder={t('settingsLocationCity')}
            options={province?.cities.map((item) => ({ value: item.code, label: item.name })) ?? []}
            onChange={(value) => {
              if (province) {
                setLocation({ region: 'CN', province: province.code, city: value })
              }
            }}
          />
        </>
      ) : (
        <Select
          ariaLabel={t('settingsLocationRegion')}
          className={styles.regionSelect}
          value={location?.region ?? ''}
          placeholder={t('settingsLocationRegion')}
          options={regionCodes
            .map((code) => ({ value: code, label: getRegionName(code, locale) }))
            .sort((a, b) => a.label.localeCompare(b.label, locale))}
          onChange={(value) => setLocation({ region: value })}
        />
      )}
    </div>
  )

  // 移动端在悬浮窗里：标签在上、选择器在下（不再用桌面 SettingCell 行）
  if (isMobile) {
    return (
      <div className={styles.locationSheetColumn}>
        <span className={styles.locationSheetLabel}>{t('settingsLocation')}</span>
        {selectors}
      </div>
    )
  }

  return (
    <SettingCell
      label={t('settingsLocation')}
      status={null}
      className={styles.locationCell}
      action={selectors}
    />
  )
}

/** 本机用户名：行内只展示值（居右），点击弹窗修改；无法从开放平台同步，仅本地保存 */
const UserNameSetting = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const userName = useSettings((state) => state.userName)
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState(userName)
  const displayName = userName.trim() || t('siderUserFallbackName')
  const openEditor = () => {
    setDraft(userName)
    setEditing(true)
  }
  const save = () => {
    setUserName(draft.trim())
    setEditing(false)
  }
  const row = isMobile ? (
    <button type="button" className={styles.mRow} onClick={openEditor}>
      <span className={styles.mRowLabel}>{t('settingsUserName')}</span>
      <span className={styles.mRowValue}>{displayName}</span>
      <span className={styles.mChevron}>
        <IconChevronRightOutline14 />
      </span>
    </button>
  ) : (
    <SettingCell
      label={t('settingsUserName')}
      status={null}
      action={
        <button type="button" className={styles.valueLink} onClick={openEditor}>
          {displayName}
          <IconChevronRightOutline14 />
        </button>
      }
    />
  )
  return (
    <>
      {row}
      <Modal
        open={editing}
        title={t('settingsUserName')}
        closable
        onClose={() => setEditing(false)}
        footer={
          <>
            <Button variant="outlined" size="m" onClick={() => setEditing(false)}>
              {t('cancel')}
            </Button>
            <Button variant="primary" size="m" onClick={save}>
              {t('save')}
            </Button>
          </>
        }
      >
        <input
          className={styles.nameDialogInput}
          value={draft}
          maxLength={24}
          autoFocus
          placeholder={t('settingsUserNamePlaceholder')}
          aria-label={t('settingsUserName')}
          onChange={(event) => setDraft(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === 'Enter' && !event.nativeEvent.isComposing) {
              save()
            }
          }}
        />
      </Modal>
    </>
  )
}

const LocaleSetting = () => {
  const t = useTranslate()
  const locale = effectiveLocale(useSettings((state) => state.locale))
  return (
    <SettingCell
      label={t('settingsLocalePreference')}
      status={null}
      action={
        <Select
          ariaLabel={t('settingsLocalePreference')}
          value={locale}
          options={[
            { value: 'zh-CN', label: t('settingsLocaleZhCN'), lang: 'zh-CN' },
            { value: 'en-US', label: t('settingsLocaleEnUS'), lang: 'en' },
          ]}
          onChange={setLocale}
        />
      }
    />
  )
}

/** 朗读音色：stella（海星，女声）/ tide（暗潮，男声） */
const TtsVoiceSetting = () => {
  const t = useTranslate()
  const ttsVoice = useSettings((state) => state.ttsVoice)
  return (
    <SettingCell
      label={t('settingsTtsVoice')}
      status={null}
      action={
        <Select
          ariaLabel={t('settingsTtsVoice')}
          value={ttsVoice}
          options={[
            { value: 'stella', label: t('settingsTtsVoiceStella') },
            { value: 'tide', label: t('settingsTtsVoiceTide') },
          ]}
          onChange={setTtsVoice}
        />
      }
    />
  )
}

/** 覆盖导入的二次确认，叠在设置弹窗上 */
const ImportConfirm = ({
  open,
  historyImport,
}: {
  open: boolean
  historyImport: ReturnType<typeof useHistoryImport>
}) => {
  const t = useTranslate()
  return (
    <Modal
      open={open}
      title={t('historyImportConfirmTitle')}
      className={styles.importConfirm}
      onClose={historyImport.cancel}
      footer={
        <>
          <Button variant="outlined" size="m" autoFocus onClick={historyImport.cancel}>
            {t('cancel')}
          </Button>
          <Button variant="dangerOutlined" size="m" onClick={() => void historyImport.confirm()}>
            {t('historyImportConfirm')}
          </Button>
        </>
      }
    >
      <div className={styles.importConfirmText}>{t('historyImportConfirmDescription')}</div>
    </Modal>
  )
}

const themeOptions: { value: ThemePreference; label: TranslationKey; icon: ReactNode }[] = [
  {
    value: 'light',
    label: 'avatarMenuSettingsDialogThemeSelectLightOption',
    icon: <IconLightOutline16 />,
  },
  {
    value: 'dark',
    label: 'avatarMenuSettingsDialogThemeSelectDarkOption',
    icon: <IconDarkOutline16 />,
  },
  {
    value: 'system',
    label: 'avatarMenuSettingsDialogThemeSelectSystemOption',
    icon: <IconFollowsystemOutline16 />,
  },
]

/**
 * 主题项：标题下方浅色 / 深色 / 跟随系统三个选块。
 * 与下方语言选项连续排列。
 */
const ThemeSetting = () => {
  const t = useTranslate()
  const themePreference = useSettings((state) => state.themePreference)
  const label = t('avatarMenuSettingsDialogThemeItemLabel')
  return (
    <div className={styles.theme}>
      {label}
      <div role="radiogroup" aria-label={label} className={styles.themeOptions}>
        {themeOptions.map((option) => (
          <button
            key={option.value}
            type="button"
            role="radio"
            aria-checked={themePreference === option.value}
            className={clsx(
              styles.themeOption,
              themePreference === option.value && styles.themeOptionSelected
            )}
            onClick={() => setThemePreference(option.value)}
          >
            {option.icon}
            {t(option.label)}
          </button>
        ))}
      </div>
    </div>
  )
}

const DefaultModeSetting = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const showModeSelector = useSettings((state) => state.showModeSelector)
  const defaultModeId = useSettings((state) => state.defaultModeId)
  const modeOrder: readonly ModeId[] = ['chat', 'expert', 'create']
  const selectorSwitch = (
    <Switch
      on={showModeSelector}
      onChange={setShowModeSelector}
      ariaLabel={t('settingsShowModeSelector')}
    />
  )
  const modeSelect = (
    <Select
      ariaLabel={t('settingsDefaultMode')}
      value={defaultModeId}
      options={modeOrder.map((id) => ({ value: id, label: t(MODE_PROFILES[id].labelKey) }))}
      onChange={setDefaultModeId}
    />
  )
  if (isMobile) {
    return (
      <>
        <div className={styles.mRow}>
          <span className={styles.mRowLabel}>{t('settingsShowModeSelector')}</span>
          {selectorSwitch}
        </div>
        {showModeSelector ? null : (
          <div className={styles.mRow}>
            <span className={styles.mRowLabel}>{t('settingsDefaultMode')}</span>
            {modeSelect}
          </div>
        )}
      </>
    )
  }
  return (
    <>
      <SettingCell
        label={t('settingsShowModeSelector')}
        description={t('settingsShowModeSelectorDesc')}
        status={null}
        action={selectorSwitch}
      />
      {showModeSelector ? null : (
        <SettingCell label={t('settingsDefaultMode')} status={null} action={modeSelect} />
      )}
    </>
  )
}

/** 运行时应用版本：构建时写入 meta[name=application-version] */
type Status = (TranslationMessage & { error?: boolean; reason?: TranslationKey }) | null

/** 导出失败附带原因：预期的错误用对应文案作原因，其他错误用错误信息。 */
const errorStatus = (key: TranslationKey, error: unknown): Status => ({
  key,
  ...(error instanceof BackupError
    ? { reason: error.key }
    : { params: { message: error instanceof Error ? error.message : String(error) } }),
  error: true,
})

const SettingCell = ({
  label,
  description,
  status,
  action,
  className,
}: {
  label: string
  description?: string
  status: Status
  action: ReactNode
  className?: string
}) => {
  const t = useTranslate()
  return (
    <div className={clsx(styles.cell, styles.row, className)}>
      <div className={styles.text}>
        <div className={styles.label}>{label}</div>
        {status || description ? (
          <div className={clsx(styles.description, status?.error && styles.error)}>
            {status
              ? t(status.key, status.reason ? { message: t(status.reason) } : status.params)
              : description}
          </div>
        ) : null}
      </div>
      {action}
    </div>
  )
}

/** 选文件后先提示覆盖；确认后才检查文件并执行导入，任何错误都提示导入失败。 */
const useHistoryImport = () => {
  const [file, setFile] = useState<File | null>(null)
  const [busy, setBusy] = useState(false)
  const [status, setStatus] = useState<Status>(null)
  const importing = useRef(false)
  const isMobile = useIsMobile()

  const confirm = async () => {
    if (!file || importing.current) {
      return
    }
    importing.current = true
    setFile(null)
    setBusy(true)
    setStatus(null)
    try {
      const { imported } = await importHistory(file)
      const done: Status =
        imported === 0
          ? { key: 'historyImportedNone' }
          : {
              key: imported === 1 ? 'historyImportedOne' : 'historyImported',
              params: { count: imported },
            }
      setStatus(done)
      if (isMobile) {
        showToast(done)
      }
    } catch {
      setStatus({ key: 'historyImportFailed', error: true })
      if (isMobile) {
        showToast({ key: 'historyImportFailed', type: 'error' })
      }
    } finally {
      importing.current = false
      setBusy(false)
    }
  }

  return { file, busy, status, select: setFile, cancel: () => setFile(null), confirm }
}

/** 导入 = 合并：选中文件与本地会话合并，已存在的会话与附件跳过。 */
const ImportHistory = ({
  historyImport,
  disabled,
}: {
  historyImport: ReturnType<typeof useHistoryImport>
  disabled: boolean
}) => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const inputRef = useRef<HTMLInputElement>(null)
  const input = (
    <input
      ref={inputRef}
      type="file"
      accept=".zip,application/zip,application/x-zip-compressed"
      hidden
      onChange={(event) => {
        const file = event.target.files?.[0]
        event.target.value = ''
        if (file) {
          historyImport.select(file)
        }
      }}
    />
  )

  if (isMobile) {
    return (
      <>
        <button
          type="button"
          className={styles.mRow}
          disabled={disabled}
          onClick={() => inputRef.current?.click()}
        >
          <span className={styles.mRowLabel}>{t('historyImport')}</span>
          <span className={styles.mChevron}>
            <IconUploadOutline14 />
          </span>
        </button>
        {input}
      </>
    )
  }

  return (
    <SettingCell
      label={t('historyImport')}
      description={t('historyImportDescription')}
      status={historyImport.status}
      action={
        <>
          <Button
            variant="outlined"
            size="m"
            className={clsx(styles.cellButton, styles.uploadButton)}
            disabled={disabled}
            onClick={() => inputRef.current?.click()}
          >
            <IconUploadOutline14 />
            {t('upload')}
          </Button>
          {input}
        </>
      }
    />
  )
}

/** 将全部会话及图片导出为 ZIP 文件并下载；也可勾选部分会话导出 */
const ExportHistory = ({ disabled }: { disabled: boolean }) => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const empty = useChatStore((state) => state.sessions.length === 0)
  const [busy, setBusy] = useState(false)
  const [picker, setPicker] = useState(false)
  const [status, setStatus] = useState<Status>(null)

  const onExport = async () => {
    setBusy(true)
    setStatus(null)
    try {
      const { name, blob } = await exportHistory()
      downloadBlob(name, blob)
    } catch (error) {
      setStatus(errorStatus('historyExportFailed', error))
    } finally {
      setBusy(false)
    }
  }

  if (isMobile) {
    return (
      <>
        <button
          type="button"
          className={styles.mRow}
          disabled={disabled || busy || empty}
          onClick={() => setPicker(true)}
        >
          <span className={styles.mRowLabel}>{t('exportAllLabel')}</span>
          <span className={styles.mChevron}>
            <IconChevronRightOutline14 />
          </span>
        </button>
        {picker ? (
          <ExportPicker
            onClose={() => setPicker(false)}
            onExported={(count) => {
              showToast({ key: 'exportDone', params: { count } })
              setPicker(false)
            }}
          />
        ) : null}
      </>
    )
  }

  return (
    <>
      <SettingCell
        label={t('exportAllLabel')}
        description={t('historyExportDescription')}
        status={status}
        action={
          <>
            <Button
              variant="outlined"
              size="m"
              className={styles.cellButton}
              disabled={disabled || busy || empty}
              onClick={() => setPicker(true)}
            >
              {t('exportChoose')}
            </Button>
            <Button
              variant="outlined"
              size="m"
              className={styles.cellButton}
              disabled={disabled || busy || empty}
              onClick={() => void onExport()}
            >
              <IconDownloadOutline16 />
              {t('exportAllDownload')}
            </Button>
          </>
        }
      />
      {picker ? (
        <ExportPicker
          onClose={() => setPicker(false)}
          onExported={(count) => setStatus({ key: 'exportDone', params: { count } })}
        />
      ) : null}
    </>
  )
}

const AVATAR_SIZE = 128
const CROP_VIEW = 240

/** 头像裁剪弹窗：圆形取景，拖动调整位置、滑杆缩放，确认后输出 128px JPEG dataURL */
const AvatarCropDialog = ({
  src,
  onCancel,
  onConfirm,
}: {
  src: string
  onCancel: () => void
  onConfirm: (dataUrl: string) => void
}) => {
  const t = useTranslate()
  const [image, setImage] = useState<HTMLImageElement | null>(null)
  const [zoom, setZoom] = useState(1)
  const [offset, setOffset] = useState({ x: 0, y: 0 })
  const drag = useRef<{ x: number; y: number; ox: number; oy: number } | null>(null)

  useEffect(() => {
    const img = new Image()
    img.onload = () => setImage(img)
    img.src = src
    return () => {
      img.onload = null
    }
  }, [src])

  const base = image ? Math.max(CROP_VIEW / image.width, CROP_VIEW / image.height) : 1
  const displayW = image ? image.width * base * zoom : CROP_VIEW
  const displayH = image ? image.height * base * zoom : CROP_VIEW
  const maxX = Math.max(0, (displayW - CROP_VIEW) / 2)
  const maxY = Math.max(0, (displayH - CROP_VIEW) / 2)
  const clampOffset = (x: number, y: number) => ({
    x: Math.max(-maxX, Math.min(maxX, x)),
    y: Math.max(-maxY, Math.min(maxY, y)),
  })

  const confirm = () => {
    if (!image) {
      return
    }
    const canvas = document.createElement('canvas')
    canvas.width = AVATAR_SIZE
    canvas.height = AVATAR_SIZE
    const ctx = canvas.getContext('2d')
    if (!ctx) {
      return
    }
    const scale = AVATAR_SIZE / CROP_VIEW
    const width = displayW * scale
    const height = displayH * scale
    ctx.drawImage(
      image,
      (AVATAR_SIZE - width) / 2 + offset.x * scale,
      (AVATAR_SIZE - height) / 2 + offset.y * scale,
      width,
      height
    )
    onConfirm(canvas.toDataURL('image/jpeg', 0.88))
  }

  return (
    <Modal
      open
      title={t('settingsAvatarCrop')}
      closable
      onClose={onCancel}
      footer={
        <>
          <Button variant="outlined" size="m" onClick={onCancel}>
            {t('cancel')}
          </Button>
          <Button variant="primary" size="m" onClick={confirm}>
            {t('save')}
          </Button>
        </>
      }
    >
      <div
        className={styles.cropViewport}
        onPointerDown={(event) => {
          event.currentTarget.setPointerCapture(event.pointerId)
          drag.current = {
            x: event.clientX,
            y: event.clientY,
            ox: offset.x,
            oy: offset.y,
          }
        }}
        onPointerMove={(event) => {
          const current = drag.current
          if (!current) {
            return
          }
          setOffset(
            clampOffset(
              current.ox + event.clientX - current.x,
              current.oy + event.clientY - current.y
            )
          )
        }}
        onPointerUp={() => {
          drag.current = null
        }}
        onPointerCancel={() => {
          drag.current = null
        }}
      >
        {image ? (
          <img
            className={styles.cropImage}
            src={src}
            alt=""
            draggable={false}
            style={{
              width: displayW,
              height: displayH,
              left: `calc(50% + ${offset.x}px)`,
              top: `calc(50% + ${offset.y}px)`,
            }}
          />
        ) : null}
        <span className={styles.cropRing} aria-hidden />
      </div>
      <div className={styles.cropHint}>{t('settingsAvatarCropHint')}</div>
      <input
        type="range"
        min={1}
        max={3}
        step={0.01}
        value={zoom}
        aria-label={t('settingsAvatarCropZoom')}
        className={styles.cropRange}
        onChange={(event) => setZoom(Number(event.target.value))}
      />
    </Modal>
  )
}

/** 头像圆形控件：点击选图后进入裁剪弹窗，setAvatar(null) 移除 */
const AvatarControl = () => {
  const t = useTranslate()
  const avatar = useSettings((state) => state.avatar)
  const userName = useSettings((state) => state.userName)
  const inputRef = useRef<HTMLInputElement>(null)
  const [cropSrc, setCropSrc] = useState<string | null>(null)
  const fallbackName = userName.trim() || t('siderUserFallbackName')

  const onFile = (file: File | undefined) => {
    if (!file) {
      return
    }
    if (!file.type.startsWith('image/') || file.size > 12 * 1024 * 1024) {
      showToast({ key: 'settingsAvatarTooLarge', type: 'error' })
      return
    }
    const reader = new FileReader()
    reader.onload = () => setCropSrc(String(reader.result))
    reader.onerror = () => showToast({ key: 'settingsAvatarTooLarge', type: 'error' })
    reader.readAsDataURL(file)
  }

  return (
    <span className={styles.avatarControls}>
      <button
        type="button"
        className={styles.avatarButton}
        aria-label={t('settingsAvatar')}
        onClick={() => inputRef.current?.click()}
      >
        {avatar ? (
          <img className={styles.avatarImage} src={avatar} alt="" />
        ) : (
          <span aria-hidden={true}>{fallbackName.charAt(0).toUpperCase()}</span>
        )}
        <span className={styles.avatarEditBadge}>
          <IconCameraOutline20 />
        </span>
      </button>
      {avatar ? (
        <button
          type="button"
          className={styles.avatarRemove}
          aria-label={t('settingsAvatarRemove')}
          onClick={() => setAvatar(null)}
        >
          <IconCloseOutline16 />
        </button>
      ) : null}
      <input
        ref={inputRef}
        type="file"
        accept="image/*"
        hidden
        onChange={(event) => {
          const file = event.target.files?.[0]
          event.target.value = ''
          onFile(file)
        }}
      />
      {cropSrc ? (
        <AvatarCropDialog
          src={cropSrc}
          onCancel={() => setCropSrc(null)}
          onConfirm={(dataUrl) => {
            setAvatar(dataUrl)
            setCropSrc(null)
          }}
        />
      ) : null}
    </span>
  )
}

/** 头像：桌面为行控件，移动端为卡片内行 */
const AvatarSetting = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  if (isMobile) {
    return (
      <div className={styles.mRow}>
        <span className={styles.mRowLabel}>{t('settingsAvatar')}</span>
        <AvatarControl />
      </div>
    )
  }
  return (
    <SettingCell
      label={t('settingsAvatar')}
      description={t('settingsAvatarHint')}
      status={null}
      action={<AvatarControl />}
    />
  )
}

const currencySymbol = (currency: string): string =>
  currency === 'CNY' ? '¥' : currency === 'USD' ? '$' : `${currency} `

const balanceText = (info: BalanceInfo): string =>
  `${currencySymbol(info.currency)}${info.totalBalance}`

/** 账号与余额：GET /user/balance（不产生费用）；错误按 401 / 网络 / 不可用分类提示 */
const BalanceSetting = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const apiKey = useSettings((state) => state.apiKey)
  const [state, setState] = useState<{
    status: 'idle' | 'loading' | 'ok' | 'error'
    balance?: AccountBalance
    error?: TranslationMessage
  }>({ status: 'idle' })
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    if (!apiKey) {
      setState({ status: 'idle' })
      return
    }
    const controller = new AbortController()
    // 刷新期间保留上一次余额，避免闪「查询中 / 账号暂不可用」
    setState((previous) => ({ ...previous, status: 'loading' }))
    fetchAccountBalance(apiKey, controller.signal)
      .then((balance) => setState({ status: 'ok', balance }))
      .catch((error: unknown) => {
        if (controller.signal.aborted) {
          return
        }
        if (error instanceof ApiError && error.status === 401) {
          setState({ status: 'error', error: { key: 'settingsBalanceKeyInvalid' } })
        } else {
          setState({ status: 'error', error: { key: 'settingsBalanceFailed' } })
        }
      })
    return () => controller.abort()
  }, [apiKey, attempt])

  // 余额自动更新：打开时拉取一次（上方 effect），之后每 60s、回到前台或窗口重新聚焦时刷新
  useEffect(() => {
    if (!apiKey) {
      return
    }
    const refresh = () => setAttempt((n) => n + 1)
    const timer = window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        refresh()
      }
    }, 60_000)
    const onVisibility = () => {
      if (document.visibilityState === 'visible') {
        refresh()
      }
    }
    window.addEventListener('focus', refresh)
    document.addEventListener('visibilitychange', onVisibility)
    return () => {
      window.clearInterval(timer)
      window.removeEventListener('focus', refresh)
      document.removeEventListener('visibilitychange', onVisibility)
    }
  }, [apiKey])

  if (isMobile) {
    const balanceValue = state.balance?.balances.map(balanceText).join(' / ')
    // 刷新中保留上次数值（只有首次查询才显示「查询中」）
    const value = !apiKey
      ? t('settingsBalanceNoKey')
      : balanceValue
        ? balanceValue
        : state.status === 'loading'
          ? t('settingsBalanceQuerying')
          : state.status === 'error' && state.error
            ? t(state.error.key, state.error.params)
            : t('settingsBalanceUnavailable')
    const isError =
      state.status === 'error' ||
      (state.status === 'ok' && state.balance !== undefined && !state.balance.isAvailable)
    return (
      <>
        <button
          type="button"
          className={styles.mRow}
          disabled={!apiKey}
          onClick={() => setAttempt((n) => n + 1)}
        >
          <span className={styles.mRowLabel}>{t('settingsAccountBalance')}</span>
          <span className={clsx(styles.mBalanceValue, isError && styles.error)}>{value}</span>
        </button>
        <div className={styles.mRow}>
          <span className={styles.mRowLabel}>{t('more')}</span>
          <span className={styles.balanceOps}>
            <button
              type="button"
              className={styles.balanceOpGhost}
              onClick={() => openPlatform(PLATFORM_LINKS.usage)}
            >
              {t('settingsUsageQuery')}
            </button>
            <button
              type="button"
              className={styles.balanceOpPrimary}
              onClick={() => openPlatform(PLATFORM_LINKS.topUp)}
            >
              {t('settingsTopUp')}
            </button>
          </span>
        </div>
      </>
    )
  }

  // 桌面：对齐官方「充值余额」卡——只显总余额大字，充值/赠送拆分不再展示
  const unavailable = state.balance !== undefined && !state.balance.isAvailable
  const hint = unavailable
    ? t('settingsBalanceUnavailable')
    : state.status === 'error' && state.error && !state.balance
      ? t(state.error.key, state.error.params)
      : ''
  const isError = state.status === 'error' || unavailable
  const balanceValue = state.balance?.balances.map((info) => balanceText(info)).join(' / ') ?? ''
  const refreshing = state.status === 'loading'
  return (
    <div className={styles.balanceCard}>
      <button
        type="button"
        className={styles.balanceCardRow}
        disabled={!apiKey}
        onClick={() => setAttempt((n) => n + 1)}
      >
        <span className={styles.balanceCardLabel}>{t('settingsAccountBalance')}</span>
        <span className={clsx(styles.balanceCardHint, isError && styles.error)}>{hint}</span>
        <span
          className={clsx(
            styles.balanceCardValue,
            isError && styles.error,
            refreshing && styles.balanceRefreshing
          )}
        >
          {balanceValue}
        </span>
      </button>
      <div className={styles.balanceCardMore}>
        <span className={styles.balanceCardMoreLabel}>{t('more')}</span>
        <span className={styles.balanceOps}>
          <button
            type="button"
            className={styles.balanceOpGhost}
            onClick={() => openPlatform(PLATFORM_LINKS.usage)}
          >
            {t('settingsUsageQuery')}
          </button>
          <button
            type="button"
            className={styles.balanceOpPrimary}
            onClick={() => openPlatform(PLATFORM_LINKS.topUp)}
          >
            {t('settingsTopUp')}
          </button>
        </span>
      </div>
    </div>
  )
}

/** 关于：版本 + 非官方声明；桌面为分组内容，移动端为根页内联卡片 */

/** 开放平台跳转地址：官方无公开用量 API（auth.md §2），用量/充值/账号信息都引导到平台网页 */
const PLATFORM_LINKS = {
  usage: 'https://platform.deepseek.com/usage',
  topUp: 'https://platform.deepseek.com/topup',
  account: 'https://platform.deepseek.com/api_keys',
} as const

const openPlatform = (path: string) => {
  window.open(path, '_blank', 'noopener,noreferrer')
}

/** 开放平台跳转行：桌面为行控件右值「前往 ↗」，移动端为卡片行 */
const PlatformLinkRow = ({ label, path }: { label: string; path: string }) => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  if (isMobile) {
    return (
      <button type="button" className={styles.mRow} onClick={() => openPlatform(path)}>
        <span className={styles.mRowLabel}>{label}</span>
        <span className={styles.mRowValue}>{t('settingsGo')}</span>
        <span className={clsx(styles.mChevron, styles.goChevron)}>
          <IconRightUpOutline14 />
        </span>
      </button>
    )
  }
  return (
    <SettingCell
      label={label}
      status={null}
      action={
        <button type="button" className={styles.platformLink} onClick={() => openPlatform(path)}>
          {t('settingsGo')}
          <IconRightUpOutline14 />
        </button>
      }
    />
  )
}

/** 官方样式单选悬浮窗：图标+标题居中、radio 圆环列表、底部确认；遮罩/Esc 为取消 */
const ThinkingCollapseSetting = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const on = useSettings((state) => state.thinkingAutoCollapse)
  const sw = (
    <Switch
      on={on}
      onChange={setThinkingAutoCollapse}
      ariaLabel={t('settingsThinkingAutoCollapse')}
    />
  )
  if (isMobile) {
    return (
      <div className={styles.mRow}>
        <span className={styles.mRowLabel}>{t('settingsThinkingAutoCollapse')}</span>
        {sw}
      </div>
    )
  }
  return <SettingCell label={t('settingsThinkingAutoCollapse')} status={null} action={sw} />
}
