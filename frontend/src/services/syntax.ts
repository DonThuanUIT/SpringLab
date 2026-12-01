import { createHighlighterCore } from '@shikijs/core';
import { createJavaScriptRegexEngine } from '@shikijs/engine-javascript';
import oneDarkPro from '@shikijs/themes/one-dark-pro';

const grammars = {
  java: () => import('@shikijs/langs/java'),
  json: () => import('@shikijs/langs/json'),
  sql: () => import('@shikijs/langs/sql'),
};

export type SyntaxLanguage = keyof typeof grammars;
export type SyntaxToken = { content: string; color?: string; fontStyle?: number };

let highlighter: ReturnType<typeof createHighlighterCore> | undefined;
const loadedGrammars = new Map<SyntaxLanguage, Promise<void>>();

export async function highlight(code: string, language: SyntaxLanguage): Promise<SyntaxToken[][]> {
  highlighter ??= createHighlighterCore({
    themes: [oneDarkPro],
    langs: [],
    engine: createJavaScriptRegexEngine(),
  });
  const instance = await highlighter;
  let grammar = loadedGrammars.get(language);
  if (!grammar) {
    grammar = instance.loadLanguage(grammars[language]());
    loadedGrammars.set(language, grammar);
  }
  await grammar;
  return instance.codeToTokensBase(code, { lang: language, theme: oneDarkPro.name });
}
