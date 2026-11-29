import clsx from 'clsx'
import { useEffect, useState } from 'react'
import { pushEscLayer } from '../../app/shortcuts.js'
import { effectiveLocale, useTranslate } from '../../i18n/index.js'
import { copyText } from '../../utils/clipboard.js'
import { useSettings } from '../../services/settings.js'
import { Button } from '../base/Button.js'
import { showToast } from '../base/toastState.js'
import { IconChevronLeftOutline20, IconChevronRightOutline14, IconEditOutline16 } from '../base/icons.js'
import { WhaleMark } from '../brand/WhaleMark.js'
import {
  FAQ_CATEGORIES,
  FAQ_ITEMS,
  faqText,
  type FaqCategoryId,
} from '../settings/helpFaq.js'
import { closeHelpPage, useHelpPage } from './helpPageState.js'
import styles from './HelpPage.module.css'

const GITHUB_ISSUES_URL = 'https://github.com/citynanflower/deepseek-chatbot/issues/new/choose'

const appVersion = (): string =>
  document.querySelector('meta[name="application-version"]')?.getAttribute('content') ?? ''

/** 帮助与反馈：全屏独立页；桌面左分类 + 右内容，窄屏分类横向排列 */
export const HelpPage = () => {
  const t = useTranslate()
  const open = useHelpPage((state) => state.open)
  const locale = effectiveLocale(useSettings((state) => state.locale))
  const [category, setCategory] = useState<FaqCategoryId>('account')
  const [openId, setOpenId] = useState<string | null>(null)
  useEffect(() => {
    if (!open) {
      return
    }
    return pushEscLayer(() => {
      closeHelpPage()
      return true
    })
  }, [open])
  if (!open) {
    return null
  }
  const current = FAQ_CATEGORIES.find((item) => item.id === category) ?? FAQ_CATEGORIES[0]
  const items = FAQ_ITEMS.filter((item) => item.category === category)
  const openIssues = () => window.open(GITHUB_ISSUES_URL, '_blank', 'noopener,noreferrer')
  const copyDeviceInfo = async () => {
    const ok = await copyText(
      `App: ChatBot for DeepSeek Web ${appVersion()}\nBrowser: ${navigator.userAgent}`
    )
    showToast(ok ? { key: 'helpDeviceInfoCopied' } : { key: 'copyFailed' })
  }
  return (
    <div className={styles.page}>
      <header className={styles.header}>
        <button
          type="button"
          className={styles.back}
          aria-label={t('back')}
          onClick={closeHelpPage}
        >
          <IconChevronLeftOutline20 />
        </button>
        <div className={styles.brand}>
          <WhaleMark size={28} still />
          <span className={styles.brandName}>ChatBot</span>
          <span className={styles.brandSub}>for DeepSeek</span>
          <span className={styles.title}>{t('settingsHelpFeedback')}</span>
        </div>
      </header>
      <div className={styles.body}>
        <aside className={styles.sidebar}>
          <nav className={styles.categories} aria-label={t('settingsHelpFeedback')}>
            {FAQ_CATEGORIES.map((item) => (
              <button
                key={item.id}
                type="button"
                aria-current={category === item.id ? 'page' : undefined}
                className={clsx(styles.category, category === item.id && styles.categoryOn)}
                onClick={() => {
                  setCategory(item.id)
                  setOpenId(null)
                }}
              >
                {faqText(locale, item.label)}
              </button>
            ))}
          </nav>
          <button type="button" className={styles.feedbackButton} onClick={openIssues}>
            <IconEditOutline16 />
            {t('helpFeedbackSubmit')}
          </button>
        </aside>
        <main className={styles.content}>
          <h1 className={styles.heading}>{faqText(locale, current.label)}</h1>
          {category === 'feedback' ? (
            <div className={styles.feedbackCard}>
              <div className={styles.feedbackTitle}>{t('helpFeedbackTitle')}</div>
              <div className={styles.feedbackDesc}>{t('helpFeedbackDesc')}</div>
              <div className={styles.feedbackActions}>
                <Button size="m" onClick={openIssues}>
                  {t('agreementGoIssues')}
                </Button>
                <Button size="m" variant="outlined" onClick={() => void copyDeviceInfo()}>
                  {t('helpCopyDeviceInfo')}
                </Button>
              </div>
            </div>
          ) : (
            <div className={styles.list}>
              {items.map((item) => {
                const expanded = openId === item.id
                return (
                  <div key={item.id} className={styles.item}>
                    <button
                      type="button"
                      className={styles.question}
                      aria-expanded={expanded}
                      onClick={() => setOpenId(expanded ? null : item.id)}
                    >
                      <span>{faqText(locale, item.question)}</span>
                      <span
                        className={clsx(
                          styles.chevron,
                          expanded && styles.chevronOpen
                        )}
                      >
                        <IconChevronRightOutline14 />
                      </span>
                    </button>
                    {expanded ? (
                      <div className={styles.answer}>{faqText(locale, item.answer)}</div>
                    ) : null}
                  </div>
                )
              })}
            </div>
          )}
        </main>
      </div>
      <button type="button" className={styles.mobileFeedback} onClick={openIssues}>
        <IconEditOutline16 />
        {t('helpFeedbackSubmit')}
      </button>
    </div>
  )
}
