import clsx from 'clsx'
import { useEffect, useRef, useState, type ReactNode } from 'react'
import {
  IconBackOutline20,
  IconAppearanceOutline16,
  IconCameraOutline20,
  IconChevronLeftOutline20,
  IconChevronRightOutline14,
  IconCloseOutline16,
  IconDarkOutline16,
  IconDataOutline16,
  IconDownloadOutline16,
  IconFollowsystemOutline16,
  IconFontSizeOutline16,
  IconGlobeLanguageOutline14,
  IconHelpCircleOutline16,
  IconInfoOutline16,
  IconLightOutline16,
  IconLocationOutline16,
  IconPersonalizeWandOutline16,
  IconPlayMediaOutline16,
  IconRightUpOutline14,
  IconSettingsOutline16,
  IconAgreementOutline16,
  IconSlidersOutline16,
  IconUploadOutline14,
  IconUserOutline16,
  IconVibrateOutline16,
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
import { useIsMobile } from '../../app/viewport.js'
import { useChatStore } from '../../services/chat/store.js'
import { downloadBlob } from '../../utils/download.js'
import { regionCodes, getRegionName, provinces } from '../../services/location.js'
import {
  FONT_SCALES,
  isChineseBrowser,
  STANDARD_FONT_SCALE,
  setAutoMemory,
  setAvatar,
  setFontSizeFollowSystem,
  setFontSizeScale,
  setDefaultModeId,
  setHaptics,
  setMinorMode,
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
import { ApiKeyConfirm, ApiKeyField, useApiKeyEditor } from './ApiKeyField.js'
import { ContextManager } from './ContextManager.js'
import { VoiceDrawer } from './VoiceDrawer.js'
import { ExportPicker } from './ExportPicker.js'
import { PresetManager, PresetManagerView } from './PresetManager.js'
import { SharedSessions, SharedSessionsView } from './SharedSessions.js'
import { WhaleMark } from '../brand/WhaleMark.js'
import { pushEscLayer } from '../../app/shortcuts.js'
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

/** 桌面端导航：六项全部四字等长（对齐官方 web 端），官方三项在前 */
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
    value: 'personalize',
    label: 'settingDialogAsidePersonalizeLabel',
    icon: <IconSlidersOutline16 />,
  },
  {
    value: 'developer',
    label: 'settingDialogAsideDeveloperLabel',
    icon: <IconWrenchOutline16 />,
  },
  { value: 'about', label: 'settingDialogAsideAboutLabel', icon: <IconInfoOutline16 /> },
]

const SettingsContent = ({ exiting }: { exiting: boolean }) => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  // 打开时按调用方指定的分组选中，之后在弹窗内切换
  const [section, setSection] = useState(() => useSettingsDialog.getState().section)
  // 分享记录为设置内子页面：桌面换弹窗视图、移动端换整页，不另开浮窗
  const [sharedView, setSharedView] = useState(false)
  // 预设管理同样是设置内子页面（#4）
  const [presetView, setPresetView] = useState(false)
  // 移动端整页设置：根页分组卡片，行进入子页；分享记录挂在数据管理下
  // 从上下文状态卡打开时直接进上下文与记忆子页
  const [mobileSub, setMobileSub] = useState<MobileSub | null>(() => {
    const requested = useSettingsDialog.getState().mobileSub
    return isMobile && requested ? requested : null
  })
  // 语言 / 外观为官方样式单选悬浮窗，不进子页
  const [mobileSheet, setMobileSheet] = useState<null | 'locale' | 'theme'>(null)
  // 位置信息：移动端为悬浮窗（不再子页）
  const [locationSheet, setLocationSheet] = useState(false)
  // 朗读音色为官方样式抽屉（流体胶囊 + 滑动切换试听），不进子页
  const [voiceDrawer, setVoiceDrawer] = useState(false)
  // 切换分组不丢失正在输入的 API Key 与导入状态
  const apiKeyEditor = useApiKeyEditor()
  const historyImport = useHistoryImport()
  const historyDelete = useHistoryDelete()
  const ttsVoice = useSettings((state) => state.ttsVoice)
  const minorMode = useSettings((state) => state.minorMode)
  const replacingHistory = useChatStore((state) => state.importingHistory)
  const historyBusy = historyImport.busy || historyDelete.busy || replacingHistory
  const close = () => {
    if (!historyDelete.busy) {
      closeSettings()
      // 返回直接落到对话页：设置关闭时收起 underneath 的边栏
      closeMobileSider()
    }
  }
  // 移动端滚动时：顶栏出现深灰描边并收窄（随返回键一起变化）
  const [headerScrolled, setHeaderScrolled] = useState(false)
  // 切换子页时回到顶部：避免「从设置进上下文与记忆打开在按会话查看」这类残留定位
  const pageBodyRef = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (pageBodyRef.current) {
      pageBodyRef.current.scrollTop = 0
    }
  }, [mobileSub])
  // 居中黑底白字小弹窗（未成年模式/检查更新结果等），1.8s 自动消失
  const [blackTip, setBlackTip] = useState<string | null>(null)
  const tipTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const showBlackTip = (text: string) => {
    setBlackTip(text)
    if (tipTimer.current) {
      clearTimeout(tipTimer.current)
    }
    tipTimer.current = setTimeout(() => setBlackTip(null), 1800)
  }
  const checkForUpdate = () => {
    if (appVersion() && appVersion() !== LATEST_APP_VERSION) {
      setUpdateDialog(true)
    } else {
      showBlackTip(t('checkUpdateUpToDate'))
    }
  }
  const [updateDialog, setUpdateDialog] = useState(false)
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
    if (isMobile) {
      if (mobileSub !== null) {
        setMobileSub(mobileParents[mobileSub] ?? null)
        return
      }
      close()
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
  const backRef = useRef(backOneLevel)
  backRef.current = backOneLevel
  // 移动端设置是整页（非 Modal）：自行注册 Esc 层；桌面端由 Modal 的 onEscape 处理
  useEffect(() => {
    if (!isMobile) {
      return
    }
    return pushEscLayer(() => {
      backRef.current()
      return true
    })
  }, [isMobile])
  const body = sharedView ? (
    <SharedSessionsView />
  ) : presetView ? (
    <PresetManagerView />
  ) : (
    <>
      <div role="tablist" className={styles.navigation}>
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
            <AutoMemorySetting />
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
          <AboutContent />
        )}
      </div>
    </>
  )
  return (
    <>
      {isMobile ? (
        <div
          className={clsx(
            styles.page,
            exiting ? styles.pageExit : styles.pageEnter,
            styles.pageTinted
          )}
        >
          <div
            className={clsx(
              styles.pageHeader,
              styles.pageHeaderCenter,
              headerScrolled && styles.pageHeaderScrolled
            )}
          >
            <IconButton
              size="xs"
              tone="primary"
              className={styles.pageBack}
              icon={<IconChevronLeftOutline20 />}
              aria-label={t('back')}
              onClick={backOneLevel}
            />
            <div className={styles.pageTitle}>
              {mobileSub === null ? t('settings') : t(mobileSubTitles[mobileSub])}
            </div>
          </div>
          <div
            ref={pageBodyRef}
            className={styles.pageBody}
            onScroll={(event) => {
              const top = event.currentTarget.scrollTop
              setHeaderScrolled((prev) => {
                const next = top > 2
                return next === prev ? prev : next
              })
            }}
          >
            {mobileSub === null ? (
              <MobileSettingsRoot
                onOpen={(sub) => {
                  // 从设置进入上下文与记忆：不预选当前会话（顶部概览开始）
                  if (sub === 'context') {
                    useSettingsDialog.setState({ contextFromSession: false })
                  }
                  setMobileSub(sub)
                }}
                onOpenSheet={setMobileSheet}
                onOpenVoice={() => setVoiceDrawer(true)}
                onOpenLocation={() => setLocationSheet(true)}
                onCheckUpdate={checkForUpdate}
              />
            ) : mobileSub === 'shared' ? (
              <SharedSessionsView />
            ) : mobileSub === 'account' ? (
              <>
                <div className={styles.mCard}>
                  <AvatarSetting />
                  <UserNameSetting />
                  <PlatformLinkRow label={t('settingsMoreAccount')} path={PLATFORM_LINKS.account} />
                  <MobileNavRow
                    label={t('settingsMinorMode')}
                    value={minorMode ? t('settingsMinorModeOn') : t('settingsMinorModeOff')}
                    onClick={() => setMobileSub('minor')}
                  />
                </div>
                <div className={styles.mCard}>
                  <ApiKeyField editor={apiKeyEditor} />
                </div>
                <div className={styles.mCard}>
                  <BalanceSetting />
                </div>
                <ApiKeyConfirm editor={apiKeyEditor} />
                <div className={styles.groupNote}>{t('settingsAccountSyncNote')}</div>
              </>
            ) : mobileSub === 'data' ? (
              <>
                <div className={styles.mCard}>
                  <ImportHistory historyImport={historyImport} disabled={historyBusy} />
                </div>
                <div className={styles.mCard}>
                  <ExportHistory disabled={historyBusy} />
                </div>
                <div className={styles.mCard}>
                  <SharedSessions onOpen={() => setMobileSub('shared')} />
                </div>
                <div className={styles.mCard}>
                  <button
                    type="button"
                    className={clsx(styles.mRow, styles.mRowDanger)}
                    disabled={historyBusy}
                    onClick={historyDelete.open}
                  >
                    <span className={styles.mRowLabel}>{t('deleteAllSessions')}</span>
                  </button>
                </div>
              </>
            ) : mobileSub === 'fontSize' ? (
              <FontSizePage />
            ) : mobileSub === 'presets' ? (
              <div className={styles.mCard}>
                <PresetManagerView />
              </div>
            ) : mobileSub === 'context' ? (
              <div className={styles.mCard}>
                <ContextManager />
              </div>
            ) : mobileSub === 'agreement' ? (
              <AgreementPage />
            ) : mobileSub === 'minor' ? (
              <MinorModePage onDone={() => setMobileSub('account')} showTip={showBlackTip} />
            ) : mobileSub === 'help' ? (
              <HelpFeedbackPage />
            ) : mobileSub === 'personalize' ? (
              <>
                <div className={styles.mGroup}>
                  <div className={styles.mGroupLabel}>{t('settingsPersonalGroupDialog')}</div>
                  <div className={styles.mCard}>
                    <ThinkingCollapseSetting />
                    <DefaultModeSetting />
                  </div>
                </div>
                <div className={styles.mGroup}>
                  <div className={styles.mGroupLabel}>{t('settingsPersonalGroupMemory')}</div>
                  <div className={styles.mCard}>
                    <AutoMemorySetting />
                  </div>
                </div>
                <div className={styles.mGroup}>
                  <div className={styles.mGroupLabel}>{t('settingsPersonalGroupCreate')}</div>
                  <div className={styles.mCard}>
                    <PresetManager onOpen={() => setMobileSub('presets')} />
                  </div>
                </div>
              </>
            ) : null}
          </div>
          {blackTip ? (
            <div className={styles.blackTip} role="status">
              {blackTip}
            </div>
          ) : null}
          {updateDialog ? (
            <Modal
              title={t('checkUpdateFoundTitle')}
              closable
              className={styles.updateDialog}
              onClose={() => setUpdateDialog(false)}
            >
              <div className={styles.updateBody}>
                <WhaleMark size={44} />
                <div
                  className={styles.updateVersion}
                >{`${LATEST_APP_VERSION}(${APP_VERSION_CODE})`}</div>
                <div className={styles.updateLog}>{UPDATE_CHANGELOG}</div>
              </div>
              <Button
                className={styles.updateAction}
                onClick={() => {
                  window.open(UPDATE_DOWNLOAD_URL, '_blank', 'noopener,noreferrer')
                  setUpdateDialog(false)
                }}
              >
                {t('checkUpdateGoDownload')}
              </Button>
            </Modal>
          ) : null}
          <Modal
            open={locationSheet}
            title={t('settingsLocation')}
            onClose={() => setLocationSheet(false)}
            className={styles.locationSheetModal}
          >
            <div className={styles.locationSheetBody}>
              <LocationSetting />
            </div>
          </Modal>
          {voiceDrawer ? (
            <VoiceDrawer
              value={ttsVoice}
              onCancel={() => setVoiceDrawer(false)}
              onConfirm={() => setVoiceDrawer(false)}
            />
          ) : null}
          {mobileSheet === 'locale' ? (
            <OptionSheet
              icon={<IconGlobeLanguageOutline14 />}
              titleKey="settingsLocalePreference"
              options={[
                { value: 'system', label: t('avatarMenuSettingsDialogThemeSelectSystemOption') },
                { value: 'zh-CN', label: t('settingsLocaleZhCN') },
                { value: 'en-US', label: t('settingsLocaleEnUS') },
              ]}
              value={useSettings.getState().locale}
              onCancel={() => setMobileSheet(null)}
              onConfirm={(value) => {
                setLocale(value as LocaleSetting)
                setMobileSheet(null)
              }}
            />
          ) : mobileSheet === 'theme' ? (
            <OptionSheet
              icon={<IconLightOutline16 />}
              titleKey="settingsAppearance"
              options={themeOptions.map((option) => ({
                value: option.value,
                label: t(option.label),
              }))}
              value={useSettings.getState().themePreference}
              onCancel={() => setMobileSheet(null)}
              onConfirm={(value) => {
                setThemePreference(value as ThemePreference)
                setMobileSheet(null)
              }}
            />
          ) : null}
        </div>
      ) : (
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
      )}
      <ImportConfirm open={historyImport.file !== null} historyImport={historyImport} />
      <DeleteAllConfirm open={historyDelete.opened} historyDelete={historyDelete} />
    </>
  )
}

/** ===== 服务协议 / 未成年人模式 / 帮助与反馈 ===== */

/** 服务协议正文（中文为准，英文页暂用同一文案）：内容针对本应用撰写 */
const AGREEMENT_SECTIONS: { titleKey: TranslationKey; items: string[] }[] = [
  {
    titleKey: 'agreementUserTitle',
    items: [
      '本应用是基于官方开源示例开发的非官方 DeepSeek 客户端，与深度求索公司无关联；「DeepSeek」名称仅作描述性使用。',
      '本应用采用 BYOK（自带密钥）模式：你需要自行在 DeepSeek 开放平台申请并配置 API Key，应用不代登录、不自动创建密钥。',
      '你通过本应用发送的内容由你的 API Key 直连官方接口处理，请遵守官方服务条款与适用法律，不得生成违法违规内容。',
      '本应用按「现状」提供，开发者不对服务可用性与输出准确性作担保；使用产生的费用由你的账户自行承担。',
    ],
  },
  {
    titleKey: 'agreementPrivacyTitle',
    items: [
      '本应用不收集、不上传任何个人信息；所有对话、附件与设置仅保存在你的设备本地。',
      'API Key 仅保存在本机（可随时删除），不进日志、埋点、崩溃上报或归档分享。',
      '应用不接入任何统计/分析 SDK，也不请求账号登录。',
      '使用「删除所有历史对话」或卸载应用后，本地数据将被清除且无法找回。',
    ],
  },
  {
    titleKey: 'agreementThirdPartyTitle',
    items: [
      '本应用不向任何第三方共享你的个人信息，无内嵌第三方统计或广告 SDK。',
      '唯一的外部传输：在你主动发送消息或上传附件时，由你的 API Key 直连 DeepSeek 开放平台接口传输必要的对话内容；除此之外没有其他网络请求目的。',
    ],
  },
  {
    titleKey: 'agreementCollectTitle',
    items: [
      '不收集：姓名、手机号、精确定位、设备标识符、广告标识符等信息。',
      '仅本机保存（不上传）：API Key、会话与消息、附件、设置项（语言/主题/字号/用户名/头像/出生年月等）。',
      '出生年月仅用于在本机计算未成年人模式，不会公开或上传。',
    ],
  },
  {
    titleKey: 'agreementPermissionTitle',
    items: [
      '网络访问：直连 DeepSeek 开放平台接口（发送消息、上传附件、查询余额）。',
      '本地存储：保存会话、附件与设置。',
      '震动：操作反馈提示（可关闭）。',
      '相机/相册：拍摄或选择图片作为附件（按需授权）。',
      '麦克风：语音输入与朗读（按需授权）。',
    ],
  },
]

/** 服务协议子页：应用协议/隐私/共享清单/收集清单/权限 */
const AgreementPage = () => {
  const t = useTranslate()
  return (
    <>
      {AGREEMENT_SECTIONS.map((section) => (
        <div key={section.titleKey} className={styles.mGroup}>
          <div className={styles.mGroupLabel}>{t(section.titleKey)}</div>
          <div className={styles.mCard}>
            <div className={styles.agreementBody}>
              {section.items.map((item, index) => (
                <p key={index}>{item}</p>
              ))}
            </div>
          </div>
        </div>
      ))}
    </>
  )
}

const MINOR_WHEEL_ITEM = 40

/** 滚轮列：scroll-snap + 3D 透视（密码锁手感），居中项黑字，其余灰字 */
const MinorWheel = ({
  values,
  selected,
  onSelect,
  suffix,
  align,
}: {
  values: number[]
  selected: number
  onSelect: (value: number) => void
  suffix: string
  align: 'start' | 'end'
}) => {
  const ref = useRef<HTMLDivElement>(null)
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const raf = useRef(0)
  const [index, setIndex] = useState(() => Math.max(0, values.indexOf(selected)))

  // 距中心越远：rotateX 越大、越小、越透明 → 密码锁滚轮手感
  const apply3D = () => {
    const el = ref.current
    if (!el) {
      return
    }
    const center = el.clientHeight / 2
    Array.from(el.children).forEach((child) => {
      const item = child as HTMLElement
      const offset =
        (item.offsetTop + MINOR_WHEEL_ITEM / 2 - center - el.scrollTop) / MINOR_WHEEL_ITEM
      const clamped = Math.max(-3.5, Math.min(3.5, offset))
      item.style.transform = `rotateX(${clamped * -10}deg) scale(${1 - Math.abs(clamped) * 0.04})`
      item.style.opacity = `${Math.max(0.45, 1 - Math.abs(clamped) * 0.13)}`
    })
  }

  // 初次挂载：按真实几何把选中项滚到正中（对任意留白/行高都成立）
  useEffect(() => {
    const el = ref.current
    if (el) {
      const target = el.children[values.indexOf(selected)] as HTMLElement | undefined
      if (target) {
        el.scrollTop = Math.max(0, target.offsetTop + target.offsetHeight / 2 - el.clientHeight / 2)
      }
    }
    apply3D()
    // 仅挂载时定位
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])
  return (
    <div
      ref={ref}
      className={styles.wheelScroll}
      style={{ justifyContent: align === 'end' ? 'flex-end' : 'flex-start' }}
      onScroll={(event) => {
        cancelAnimationFrame(raf.current)
        raf.current = requestAnimationFrame(apply3D)
        const el = event.currentTarget
        if (timer.current) {
          clearTimeout(timer.current)
        }
        timer.current = setTimeout(() => {
          const next = Math.min(
            values.length - 1,
            Math.max(0, Math.round(el.scrollTop / MINOR_WHEEL_ITEM))
          )
          setIndex(next)
          if (values[next] !== selected) {
            onSelect(values[next])
          }
        }, 120)
      }}
    >
      {values.map((value, itemIndex) => (
        <div
          key={value}
          className={clsx(styles.wheelItem, itemIndex === index && styles.wheelItemOn)}
        >
          {value}
          {suffix}
        </div>
      ))}
    </div>
  )
}

/** 未成年人模式子页：出生年月滚轮 + 确认；按年龄开启/关闭并黑弹窗提示 */
const MinorModePage = ({
  onDone,
  showTip,
}: {
  onDone: () => void
  showTip: (text: string) => void
}) => {
  const t = useTranslate()
  const now = new Date()
  const years = Array.from({ length: now.getFullYear() - 1949 }, (_, index) => 1950 + index)
  const months = Array.from({ length: 12 }, (_, index) => index + 1)
  const [year, setYear] = useState(now.getFullYear() - 20)
  const [month, setMonth] = useState(now.getMonth() + 1)

  const confirm = () => {
    // 满 18 周岁的时点 = 出生月 1 日 + 18 年
    const adultAt = new Date(year, month - 1, 1)
    adultAt.setFullYear(adultAt.getFullYear() + 18)
    const isAdult = Date.now() >= adultAt.getTime()
    setMinorMode(!isAdult)
    showTip(t(isAdult ? 'minorModeOffToast' : 'minorModeOnToast'))
    onDone()
  }

  return (
    <>
      <div className={styles.minorHead}>
        <div className={styles.minorTitle}>{t('minorModeTitle')}</div>
        <div className={styles.minorDesc}>{t('minorModeDesc')}</div>
      </div>
      <div className={styles.minorWheelsLabel}>{t('minorModeBirthLabel')}</div>
      <div className={styles.minorWheels}>
        <div className={styles.wheelBand} />
        <MinorWheel
          values={years}
          selected={year}
          onSelect={setYear}
          suffix={t('minorModeYearSuffix')}
          align="end"
        />
        <MinorWheel
          values={months}
          selected={month}
          onSelect={setMonth}
          suffix={t('minorModeMonthSuffix')}
          align="start"
        />
      </div>
      <button type="button" className={styles.minorConfirm} onClick={confirm}>
        {t('confirm')}
      </button>
    </>
  )
}

/** 帮助与反馈子页：FAQ 随 App 内容同步补全，先提供反馈入口 */
const HelpFeedbackPage = () => {
  const t = useTranslate()
  return (
    <div className={styles.mCard}>
      <div className={styles.helpIntro}>{t('agreementFeedbackDesc')}</div>
      <button
        type="button"
        className={styles.mRow}
        onClick={() => {
          window.open(
            'https://github.com/citynanflower/deepseek-chatbot/issues/new/choose',
            '_blank',
            'noopener,noreferrer'
          )
        }}
      >
        <span className={styles.mRowLabel}>{t('agreementGoIssues')}</span>
        <span className={styles.mChevron}>
          <IconRightUpOutline14 />
        </span>
      </button>
    </div>
  )
}

/** 删除确认保留在设置之上；失败可重试，成功只关闭确认弹窗。 */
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

/** 本机用户名：展示在边栏底部用户 tab，无法从开放平台同步，仅本地保存 */
const UserNameSetting = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const userName = useSettings((state) => state.userName)
  const input = (
    <input
      className={styles.nameInput}
      value={userName}
      maxLength={24}
      placeholder={t('settingsUserNamePlaceholder')}
      aria-label={t('settingsUserName')}
      onChange={(event) => setUserName(event.target.value)}
    />
  )
  if (isMobile) {
    // 移动端与卡片行同构：mRowLabel 16px + 输入框撑满，避免 SettingCell 14px 标签混排
    return (
      <div className={styles.mRow}>
        <span className={styles.mRowLabel}>{t('settingsUserName')}</span>
        {input}
      </div>
    )
  }
  return <SettingCell label={t('settingsUserName')} status={null} action={input} />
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

type MobileSub =
  | 'account'
  | 'data'
  | 'shared'
  | 'fontSize'
  | 'personalize'
  | 'presets'
  | 'context'
  | 'agreement'
  | 'minor'
  | 'help'

/** 移动端子页的父级：返回键回到父级页而不是直接落根页 */
const mobileParents: Partial<Record<MobileSub, MobileSub | null>> = {
  shared: 'data',
  presets: 'personalize',
  minor: 'account',
  agreement: null,
  help: null,
}

const mobileSubTitles: Record<MobileSub, TranslationKey> = {
  account: 'settingsAccountManagement',
  data: 'settingsDataManagement',
  shared: 'sharedSessions',
  fontSize: 'settingsFontSize',
  personalize: 'settingsPersonalize',
  presets: 'settingsPresetManagement',
  context: 'settingsContextManager',
  agreement: 'settingsAboutAgreement',
  minor: 'settingsMinorMode',
  help: 'settingsHelpFeedback',
}

/** 默认模式（decisions §5）：新对话的初始模式；创作模式追加模型档位（标准 flash / 强化 pro） */
/**
 * 模式选择设置（decisions #3 补充）：二选一 ——
 * 开启模式选择（欢迎页显示轮换卡片，手动选）或关闭并直接使用默认模式（不显示选择）。
 */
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
const appVersion = (): string =>
  document.querySelector('meta[name="application-version"]')?.getAttribute('content') ?? ''

/** 应用版本号（version code）：随构建递增；检查更新时与最新版本常量比对 */
const APP_VERSION_CODE = 1
/** 线上最新版本常量：发布新版本时更新；与当前版本不一致即提示更新 */
const LATEST_APP_VERSION = '0.1.0-rc.1'
/** 发现新版本弹窗的更新日志与下载地址（GitHub Releases） */
const UPDATE_CHANGELOG = '本次更新包含稳定性改进与界面细节优化。'
const UPDATE_DOWNLOAD_URL = 'https://github.com/citynanflower/deepseek-chatbot/releases/latest'

/** 移动端导航行：图标 + 标签 + 当前值 + 箭头 */
const MobileNavRow = ({
  icon,
  label,
  value,
  onClick,
}: {
  icon?: ReactNode
  label: string
  value?: string
  onClick: () => void
}) => (
  <button type="button" className={styles.mRow} onClick={onClick}>
    {icon ? <span className={styles.mRowIcon}>{icon}</span> : null}
    <span className={styles.mRowLabel}>{label}</span>
    {value ? <span className={styles.mRowValue}>{value}</span> : null}
    <span className={styles.mChevron}>
      <IconChevronRightOutline14 />
    </span>
  </button>
)

/** 移动端设置根页：组标签在卡片外，行 = 图标 + 标签 + 当前值 + 箭头 */
const MobileSettingsRoot = ({
  onOpen,
  onOpenSheet,
  onOpenVoice,
  onOpenLocation,
  onCheckUpdate,
}: {
  onOpen: (sub: MobileSub) => void
  onOpenSheet: (sheet: 'locale' | 'theme') => void
  onOpenVoice: () => void
  /** 位置信息：悬浮窗（不是子页） */
  onOpenLocation: () => void
  onCheckUpdate: () => void
}) => {
  const t = useTranslate()
  const locale = effectiveLocale(useSettings((state) => state.locale))
  const themePreference = useSettings((state) => state.themePreference)
  const ttsVoice = useSettings((state) => state.ttsVoice)
  const haptics = useSettings((state) => state.haptics)
  const location = useSettings((state) => state.location)
  const province = provinces.find((item) => item.code === location?.province)
  const locationValue = location
    ? location.region === 'CN'
      ? [province?.name, province?.cities.find((city) => city.code === location.city)?.name]
          .filter(Boolean)
          .join(' ')
      : getRegionName(location.region, locale)
    : t('settingsLocationNotSet')
  return (
    <>
      <div className={styles.mGroup}>
        <div className={styles.mGroupLabel}>{t('settingsGroupAccount')}</div>
        <div className={styles.mCard}>
          <MobileNavRow
            icon={<IconUserOutline16 />}
            label={t('settingsAccountManagement')}
            onClick={() => onOpen('account')}
          />
          <MobileNavRow
            icon={<IconDataOutline16 />}
            label={t('settingsDataManagement')}
            onClick={() => onOpen('data')}
          />
        </div>
      </div>
      <div className={styles.mGroup}>
        <div className={styles.mGroupLabel}>{t('settingsGroupApp')}</div>
        <div className={styles.mCard}>
          <MobileNavRow
            icon={<IconGlobeLanguageOutline14 />}
            label={t('settingsLocalePreference')}
            value={locale === 'zh-CN' ? t('settingsLocaleZhCN') : t('settingsLocaleEnUS')}
            onClick={() => onOpenSheet('locale')}
          />
          <MobileNavRow
            icon={<IconAppearanceOutline16 />}
            label={t('settingsAppearance')}
            value={t(
              themeOptions.find((option) => option.value === themePreference)?.label ??
                'avatarMenuSettingsDialogThemeSelectSystemOption'
            )}
            onClick={() => onOpenSheet('theme')}
          />
          <MobileNavRow
            icon={<IconFontSizeOutline16 />}
            label={t('settingsFontSize')}
            onClick={() => onOpen('fontSize')}
          />
          <MobileNavRow
            icon={<IconPersonalizeWandOutline16 />}
            label={t('settingsPersonalize')}
            onClick={() => onOpen('personalize')}
          />
          <MobileNavRow
            icon={<IconLocationOutline16 />}
            label={t('settingsLocation')}
            value={locationValue}
            onClick={onOpenLocation}
          />
          <div className={styles.mRow}>
            <span className={styles.mRowIcon}>
              <IconVibrateOutline16 />
            </span>
            <span className={styles.mRowLabel}>{t('settingsHaptics')}</span>
            <Switch on={haptics} onChange={setHaptics} ariaLabel={t('settingsHaptics')} />
          </div>
        </div>
      </div>
      <div className={styles.mGroup}>
        <div className={styles.mGroupLabel}>{t('settingsGroupVoice')}</div>
        <div className={styles.mCard}>
          <MobileNavRow
            icon={<IconPlayMediaOutline16 />}
            label={t('settingsTtsVoice')}
            value={ttsVoice === 'stella' ? t('settingsTtsVoiceStella') : t('settingsTtsVoiceTide')}
            onClick={onOpenVoice}
          />
        </div>
      </div>
      <div className={styles.mGroup}>
        <div className={styles.mGroupLabel}>{t('settingsGroupDeveloper')}</div>
        <div className={styles.mCard}>
          <MobileNavRow
            icon={<IconSlidersOutline16 />}
            label={t('settingsContextManager')}
            onClick={() => onOpen('context')}
          />
        </div>
      </div>
      <div className={styles.mGroup}>
        <div className={styles.mGroupLabel}>{t('settingsGroupAbout')}</div>
        <div className={styles.mCard}>
          <MobileNavRow
            icon={<IconInfoOutline16 />}
            label={t('settingsAboutCheckUpdate')}
            value={`${appVersion()}(${APP_VERSION_CODE})`}
            onClick={onCheckUpdate}
          />
          <MobileNavRow
            icon={<IconAgreementOutline16 />}
            label={t('settingsAboutAgreement')}
            onClick={() => onOpen('agreement')}
          />
        </div>
      </div>
      {/* 帮助与反馈：独立部分（不属于账户/应用/关于） */}
      <div className={styles.mGroup}>
        <div className={styles.mCard}>
          <MobileNavRow
            icon={<IconHelpCircleOutline16 />}
            label={t('settingsHelpFeedback')}
            onClick={() => onOpen('help')}
          />
        </div>
      </div>
    </>
  )
}

/** `reason` 为失败原因的文案 key，展示时按当前语言翻译后填入 `message` 参数。 */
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

/** 头像压缩：等比 cover 裁剪为 128px JPEG dataURL，控制 localStorage 占用 */
const AVATAR_SIZE = 128
const processAvatar = async (file: File): Promise<string> => {
  const bitmap = await createImageBitmap(file)
  try {
    const canvas = document.createElement('canvas')
    canvas.width = AVATAR_SIZE
    canvas.height = AVATAR_SIZE
    const ctx = canvas.getContext('2d')
    if (!ctx) {
      throw new Error('canvas 2d unavailable')
    }
    const scale = Math.max(AVATAR_SIZE / bitmap.width, AVATAR_SIZE / bitmap.height)
    const width = bitmap.width * scale
    const height = bitmap.height * scale
    ctx.drawImage(bitmap, (AVATAR_SIZE - width) / 2, (AVATAR_SIZE - height) / 2, width, height)
    return canvas.toDataURL('image/jpeg', 0.85)
  } finally {
    bitmap.close()
  }
}

/** 头像圆形控件：点击上传替换，setAvatar(null) 移除 */
const AvatarControl = () => {
  const t = useTranslate()
  const avatar = useSettings((state) => state.avatar)
  const userName = useSettings((state) => state.userName)
  const inputRef = useRef<HTMLInputElement>(null)
  const fallbackName = userName.trim() || t('siderUserFallbackName')

  const onFile = async (file: File | undefined) => {
    if (!file) {
      return
    }
    try {
      setAvatar(await processAvatar(file))
    } catch {
      showToast({ key: 'settingsAvatarTooLarge', type: 'error' })
    }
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
          void onFile(file)
        }}
      />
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
const AboutContent = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  if (isMobile) {
    return null
  }
  return (
    <>
      <SettingCell
        label={t('settingsAboutVersion')}
        status={null}
        action={<span className={styles.aboutVersion}>{appVersion()}</span>}
      />
      <div className={styles.groupNote}>{t('settingsAboutDisclaimer')}</div>
    </>
  )
}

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
const OptionSheet = ({
  icon,
  titleKey,
  options,
  value,
  onCancel,
  onConfirm,
}: {
  icon: ReactNode
  titleKey: TranslationKey
  options: { value: string; label: string }[]
  value: string
  onCancel: () => void
  onConfirm: (value: string) => void
}) => {
  const t = useTranslate()
  const [pending, setPending] = useState(value)
  return (
    <Modal className={styles.sheetModal} title="" onClose={onCancel}>
      <div className={styles.sheetTitle}>
        {icon}
        {t(titleKey)}
      </div>
      <div role="radiogroup" aria-label={t(titleKey)} className={styles.sheetOptions}>
        {options.map((option) => (
          <button
            key={option.value}
            type="button"
            role="radio"
            aria-checked={pending === option.value}
            className={styles.sheetOption}
            onClick={() => setPending(option.value)}
          >
            <span
              className={clsx(styles.sheetRadio, pending === option.value && styles.sheetRadioOn)}
            />
            <span className={styles.sheetOptionLabel}>{option.label}</span>
          </button>
        ))}
      </div>
      <button type="button" className={styles.sheetConfirm} onClick={() => onConfirm(pending)}>
        {t('confirm')}
      </button>
    </Modal>
  )
}

/** 字体大小子页：预览区 + 底部贴底大卡（跟随系统 + 自绘刻度滑杆），复刻官方 */
const FontSizePage = () => {
  const t = useTranslate()
  const scale = useSettings((state) => state.fontSizeScale)
  const follow = useSettings((state) => state.fontSizeFollowSystem)
  const effective = follow ? STANDARD_FONT_SCALE : scale
  const px = (base: number) => `${Math.round(base * effective * 2) / 2}px`
  const index = (FONT_SCALES as readonly number[]).indexOf(effective)
  return (
    <>
      <div className={styles.fontSizePreview}>
        <div className={styles.fontSizePreviewBubble} style={{ fontSize: px(15) }}>
          {t('settingsFontSizePreviewTitle')}
        </div>
        <p className={styles.fontSizePreviewText} style={{ fontSize: px(16) }}>
          {t('settingsFontSizePreview1')}
        </p>
        <p className={styles.fontSizePreviewText} style={{ fontSize: px(16) }}>
          {t('settingsFontSizePreview2')}
        </p>
      </div>
      <div className={styles.fontSizeBottom}>
        <div className={styles.mRow}>
          <span className={styles.mRowLabel}>
            {t('avatarMenuSettingsDialogThemeSelectSystemOption')}
          </span>
          <Switch
            on={follow}
            onChange={setFontSizeFollowSystem}
            ariaLabel={t('avatarMenuSettingsDialogThemeSelectSystemOption')}
          />
        </div>
        <div className={styles.fontSizeScale}>
          <div className={styles.fontSizeScaleLabels}>
            <span className={styles.fontSizeScaleSmall}>A</span>
            <span className={styles.fontSizeScaleMid}>
              {follow
                ? t('avatarMenuSettingsDialogThemeSelectSystemOption')
                : t('settingsStandard')}
            </span>
            <span className={styles.fontSizeScaleLarge}>A</span>
          </div>
          <div className={styles.fontSizeSlider}>
            <div className={styles.fontSizeTrack} />
            <div className={styles.fontSizeTicks}>
              {FONT_SCALES.map((value) => (
                <span key={value} className={styles.fontSizeTick} />
              ))}
            </div>
            <div
              className={styles.fontSizeHandle}
              style={{ left: `${(index / (FONT_SCALES.length - 1)) * 100}%` }}
            />
            <input
              type="range"
              min={0}
              max={FONT_SCALES.length - 1}
              step={1}
              value={index}
              className={styles.fontSizeRange}
              aria-label={t('settingsFontSize')}
              onChange={(event) => {
                // 跟随系统时拖动滑杆 = 自动脱离跟随（不锁死），自由调整
                if (follow) {
                  setFontSizeFollowSystem(false)
                }
                setFontSizeScale(FONT_SCALES[Number(event.target.value)])
              }}
            />
          </div>
        </div>
      </div>
    </>
  )
}

/** 思考内容自动折叠（个性化）：完成后折叠思考过程；桌面为行控件，移动端为卡片行 */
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

/** 自动整理长期记忆（会产生额外 token，默认关闭） */
const AutoMemorySetting = () => {
  const t = useTranslate()
  const isMobile = useIsMobile()
  const on = useSettings((state) => state.autoMemory)
  const sw = <Switch on={on} onChange={setAutoMemory} ariaLabel={t('settingsAutoMemory')} />
  if (isMobile) {
    return (
      <div className={styles.mRow}>
        <span className={styles.mRowLabel}>{t('settingsAutoMemory')}</span>
        {sw}
      </div>
    )
  }
  return (
    <SettingCell
      label={t('settingsAutoMemory')}
      description={t('settingsAutoMemoryDesc')}
      status={null}
      action={sw}
    />
  )
}
