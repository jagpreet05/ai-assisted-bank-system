import React from 'react';

/**
 * Lightweight, dependency-free Markdown renderer tailored for AI Assistant chat messages.
 * Correctly renders:
 * - Headers (h1, h2, h3) without displaying raw `#`, `##`, `###`
 * - Bold (`**text**`, `__text__`) without raw asterisks
 * - Italics (`*text*`, `_text_`)
 * - Inline code (`` `code` ``)
 * - Bullet lists (`- `, `* `, `• `)
 * - Numbered lists (`1. `, `2. `)
 * - Clean paragraphs with proper spacing
 */
function renderInline(text) {
  if (!text) return null;

  // Split tokens by bold-italic, bold, code, and italic patterns
  const tokenRegex = /(\*\*\*[^*]+\*\*\*|\*\*[^*]+\*\*|__[^_]+__|`[^`]+`|\*[^*]+\*|_[^_]+_)/g;
  const parts = text.split(tokenRegex);

  return parts.map((part, index) => {
    if (!part) return null;

    if (part.startsWith('***') && part.endsWith('***')) {
      return (
        <strong key={index} className="font-semibold text-white">
          <em>{part.slice(3, -3)}</em>
        </strong>
      );
    }
    if ((part.startsWith('**') && part.endsWith('**')) || (part.startsWith('__') && part.endsWith('__'))) {
      return (
        <strong key={index} className="font-semibold text-white">
          {part.slice(2, -2)}
        </strong>
      );
    }
    if (part.startsWith('`') && part.endsWith('`')) {
      return (
        <code key={index} className="px-1.5 py-0.5 rounded bg-blue-500/15 text-cyan-300 font-mono text-xs border border-cyan-500/20">
          {part.slice(1, -1)}
        </code>
      );
    }
    if ((part.startsWith('*') && part.endsWith('*')) || (part.startsWith('_') && part.endsWith('_'))) {
      return (
        <em key={index} className="italic text-slate-300">
          {part.slice(1, -1)}
        </em>
      );
    }
    return part;
  });
}

export default function MarkdownContent({ content }) {
  if (!content) return null;

  const lines = content.split('\n');
  const elements = [];
  let currentList = null; // { type: 'ul' | 'ol', items: [] }

  const flushList = () => {
    if (!currentList || currentList.items.length === 0) {
      currentList = null;
      return;
    }

    if (currentList.type === 'ul') {
      elements.push(
        <ul key={`ul-${elements.length}`} className="space-y-1.5 my-2 pl-1">
          {currentList.items.map((it, idx) => (
            <li key={idx} className="flex items-start gap-2 text-slate-200 leading-relaxed">
              <span className="text-blue-400 font-bold select-none leading-relaxed">•</span>
              <span className="flex-1">{renderInline(it)}</span>
            </li>
          ))}
        </ul>
      );
    } else {
      elements.push(
        <ol key={`ol-${elements.length}`} className="space-y-1.5 my-2 pl-1">
          {currentList.items.map((it, idx) => (
            <li key={idx} className="flex items-start gap-2 text-slate-200 leading-relaxed">
              <span className="text-cyan-400 font-semibold text-xs select-none min-w-[1.25rem] pt-0.5">
                {it.num}.
              </span>
              <span className="flex-1">{renderInline(it.text)}</span>
            </li>
          ))}
        </ol>
      );
    }

    currentList = null;
  };

  lines.forEach((rawLine, idx) => {
    const line = rawLine.trim();

    if (!line) {
      flushList();
      return;
    }

    // Headings
    const h3Match = line.match(/^###\s+(.*)$/);
    if (h3Match) {
      flushList();
      elements.push(
        <h4 key={`h3-${idx}`} className="text-sm font-semibold text-blue-400 mt-2.5 mb-1 tracking-wide uppercase">
          {renderInline(h3Match[1])}
        </h4>
      );
      return;
    }

    const h2Match = line.match(/^##\s+(.*)$/);
    if (h2Match) {
      flushList();
      elements.push(
        <h3 key={`h2-${idx}`} className="text-base font-bold text-white mt-3 mb-1">
          {renderInline(h2Match[1])}
        </h3>
      );
      return;
    }

    const h1Match = line.match(/^#\s+(.*)$/);
    if (h1Match) {
      flushList();
      elements.push(
        <h2 key={`h1-${idx}`} className="text-lg font-bold text-white mt-3.5 mb-1.5">
          {renderInline(h1Match[1])}
        </h2>
      );
      return;
    }

    // Unordered List Items: -, *, •
    const ulMatch = line.match(/^[-*•]\s+(.*)$/);
    if (ulMatch) {
      if (!currentList || currentList.type !== 'ul') {
        flushList();
        currentList = { type: 'ul', items: [] };
      }
      currentList.items.push(ulMatch[1]);
      return;
    }

    // Ordered List Items: 1. , 2. 
    const olMatch = line.match(/^(\d+)\.\s+(.*)$/);
    if (olMatch) {
      if (!currentList || currentList.type !== 'ol') {
        flushList();
        currentList = { type: 'ol', items: [] };
      }
      currentList.items.push({ num: olMatch[1], text: olMatch[2] });
      return;
    }

    // Blockquote
    const quoteMatch = line.match(/^>\s*(.*)$/);
    if (quoteMatch) {
      flushList();
      elements.push(
        <blockquote key={`quote-${idx}`} className="border-l-2 border-blue-400/40 pl-3 my-2 text-slate-300 italic text-xs">
          {renderInline(quoteMatch[1])}
        </blockquote>
      );
      return;
    }

    // Standard paragraph line
    flushList();
    elements.push(
      <p key={`p-${idx}`} className="leading-relaxed text-slate-200 my-1 text-sm">
        {renderInline(line)}
      </p>
    );
  });

  flushList();

  return <div className="space-y-0.5 text-sm">{elements}</div>;
}
