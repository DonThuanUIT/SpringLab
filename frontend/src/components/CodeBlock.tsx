import { Fragment, useEffect, useMemo, useState, type CSSProperties } from 'react';
import type { SyntaxLanguage, SyntaxToken } from '../services/syntax';

type CodeLanguage = SyntaxLanguage | 'text';

const languageLabels: Record<CodeLanguage, string> = {
  java: 'Java',
  json: 'JSON',
  sql: 'SQL',
  text: 'Văn bản',
};

type Highlighted = { code: string; language: SyntaxLanguage; lines: SyntaxToken[][] };

function tokenStyle(token: SyntaxToken): CSSProperties {
  // Shiki uses a TextMate bitmask for combinations of font styles.
  const flags = Math.max(token.fontStyle ?? 0, 0);
  const decoration = [flags & 4 ? 'underline' : '', flags & 8 ? 'line-through' : ''].filter(Boolean).join(' ');
  return {
    color: token.color,
    fontStyle: flags & 1 ? 'italic' : undefined,
    fontWeight: flags & 2 ? 'bold' : undefined,
    textDecoration: decoration || undefined,
  };
}

export function CodeBlock({ code, language, label, fileName, lineNumbers = false, wrap = false }: {
  code: string;
  language: CodeLanguage;
  label: string;
  fileName?: string;
  lineNumbers?: boolean;
  wrap?: boolean;
}) {
  const [highlighted, setHighlighted] = useState<Highlighted>();
  const [copy, setCopy] = useState<{ code: string; message: string }>();
  const parts = useMemo(() => code.split(/(\r\n|\r|\n)/), [code]);

  useEffect(() => {
    if (language === 'text') return;
    let current = true;
    void import('../services/syntax')
      .then(({ highlight }) => highlight(code, language))
      .then((lines) => {
        // Preserve the source verbatim if a grammar or engine normalizes any visible characters.
        if (current && parts.every((part, index) => index % 2 !== 0 ||
          (lines[index / 2] ?? []).map((token) => token.content).join('') === part)) {
          setHighlighted({ code, language, lines });
        }
      })
      .catch(() => { /* The original text remains visible if syntax highlighting is unavailable. */ });
    return () => { current = false; };
  }, [code, language, parts]);

  const lines = highlighted?.code === code && highlighted.language === language ? highlighted.lines : undefined;
  const caption = fileName ? fileName + ' · ' + label : label;

  async function copySource() {
    try {
      await navigator.clipboard.writeText(code);
      setCopy({ code, message: 'Đã sao chép' });
    } catch {
      setCopy({ code, message: 'Không thể sao chép' });
    }
  }

  return <div className="code-block">
    <div className="code-heading">
      <span className="code-caption">
        <span className="code-language">{languageLabels[language]}</span>
        <span>{caption}</span>
      </span>
      <span className="code-actions">
        <span className="copy-status" role="status">{copy?.code === code ? copy.message : ''}</span>
        <button className="button small" type="button" aria-label={'Sao chép ' + caption} onClick={() => void copySource()}>
          Sao chép
        </button>
      </span>
    </div>
    <pre tabIndex={0} aria-label={caption + ' · ' + languageLabels[language]} className={wrap ? 'wrap' : ''}>
      <code>{parts.map((part, index) => {
        if (index % 2 !== 0) return part;
        const tokens = lines?.[index / 2];
        return <Fragment key={index}>
          {lineNumbers && <span className="code-line-number" aria-hidden="true" data-line={index / 2 + 1} />}
          {tokens ? tokens.map((token, position) =>
            <span key={position} style={tokenStyle(token)}>{token.content}</span>) : part}
        </Fragment>;
      })}</code>
    </pre>
  </div>;
}
