@file:Suppress("SpellCheckingInspection")

package org.yangdai.kori.presentation.component.note.markdown

val HTMLTemplate = """
    <!DOCTYPE html>
    <html lang="">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport"
              content="width=device-width, initial-scale=1.0, minimum-scale=1.0, maximum-scale=3.0, user-scalable=yes">
        <meta name="color-scheme" content="{{COLOR_SCHEME}}">
        <meta name="theme-color" content="{{BACKGROUND_COLOR}}">
        <title>Markdown</title>

        <style>
            ::-webkit-scrollbar {
                display: none;
            }
            :root {
                color-scheme: {{COLOR_SCHEME}};
            }
            body {
                color: {{TEXT_COLOR}};
                background-color: {{BACKGROUND_COLOR}};
                margin: 0 16px;
                font-size: {{FONT_SCALE}};
            }
            img {
                max-width: 100%;
                height: auto;
                -webkit-touch-callout: none;
                -webkit-user-select: none;
                user-select: none;
                pointer-events: auto;
                -webkit-user-drag: none;
                user-drag: none;
            }
            a { color: {{LINK_COLOR}}; }
            .user-del { text-decoration: line-through; }
            p code, li code, td code {
                background-color: {{CODE_BACKGROUND}};
                padding: 4px 4px 2px 4px;
                margin: 4px;
                border-radius: 4px;
            }
            pre {
                background-color: {{PRE_BACKGROUND}};
                display: block;
                padding: 16px;
                overflow-x: auto;
                margin: 16px 0;
            }

            blockquote {
                border-left: 4px solid {{QUOTE_BACKGROUND}};
                padding: 0;
                margin: 16px 0;
            }
            blockquote > * { margin-left: 16px; padding: 0; }
            blockquote blockquote { margin: 16px; }
            table {
                border-collapse: collapse;
                display: block;
                overflow-x: auto;
                margin: 16px 0;
            }
            th, td {
                border: 1px solid {{BORDER_COLOR}};
                padding: 6px 13px;
                line-height: 1.5;
            }
            tr:nth-child(even) { background-color: {{PRE_BACKGROUND}}; }
            video::-webkit-media-controls-fullscreen-button { display: none !important; }
            video, audio { width: 100%; }

            /* Alert Styles */
            .markdown-alert {
                padding: 8px 16px;
                margin: 16px 0;
                border-left: 4px solid;
            }

            /* All direct children share the container's horizontal padding so the
               title and body content are aligned at the same left edge. */
            .markdown-alert > * {
                margin-left: 0;
                margin-right: 0;
            }

            .markdown-alert-title {
                font-weight: 500;
                display: flex;
                align-items: center;
                margin: 0;
                padding: 0;
            }

            .markdown-alert > :not(.markdown-alert-title) {
                margin-top: 8px;
                margin-bottom: 0;
            }

            .markdown-alert-title svg {
                margin-right: 8px;
                flex-shrink: 0;
            }

            .markdown-alert-title svg path {
                fill: currentColor;
            }

            /* Alert title colors */
            .markdown-alert-note .markdown-alert-title {
                color: #4493f8;
            }

            .markdown-alert-tip .markdown-alert-title {
                color: #3fb950;
            }

            .markdown-alert-important .markdown-alert-title {
                color: #ab7df8;
            }

            .markdown-alert-warning .markdown-alert-title {
                color: #d29922;
            }

            .markdown-alert-caution .markdown-alert-title {
                color: #f85149;
            }

            /* Border colors */
            .markdown-alert-note {
                border-color: #4493f8;
            }

            .markdown-alert-tip {
                border-color: #3fb950;
            }

            .markdown-alert-important {
                border-color: #ab7df8;
            }

            .markdown-alert-warning {
                border-color: #d29922;
            }

            .markdown-alert-caution {
                border-color: #f85149;
            }

            /* Prism.js toolbar styles */
            div.code-toolbar {
            	position: relative;
            }

            div.code-toolbar > .toolbar {
            	position: absolute;
            	z-index: 10;
            	top: .3em;
            	right: .2em;
            	transition: opacity 0.3s ease-in-out;
            	opacity: 0;
            }

            div.code-toolbar:hover > .toolbar {
            	opacity: 1;
            }

            /* Separate line b/c rules are thrown out if selector is invalid.
               IE11 and old Edge versions don't support :focus-within. */
            div.code-toolbar:focus-within > .toolbar {
            	opacity: 1;
            }

            div.code-toolbar > .toolbar > .toolbar-item {
            	display: inline-block;
            }

            div.code-toolbar > .toolbar > .toolbar-item > a {
            	cursor: pointer;
            }

            div.code-toolbar > .toolbar > .toolbar-item > button {
            	background: none;
            	border: 0;
            	color: inherit;
            	font: inherit;
            	line-height: normal;
            	overflow: visible;
            	padding: 0;
            	-webkit-user-select: none; /* for button */
            	-moz-user-select: none;
            	-ms-user-select: none;
            }

            div.code-toolbar > .toolbar > .toolbar-item > a,
            div.code-toolbar > .toolbar > .toolbar-item > button,
            div.code-toolbar > .toolbar > .toolbar-item > span {
            	color: #bbb;
            	font-size: .8em;
            	padding: 0 .5em;
            	background: #f5f2f0;
            	background: rgba(224, 224, 224, 0.2);
            	box-shadow: 0 2px 0 0 rgba(0,0,0,0.2);
            	border-radius: .5em;
            }

            div.code-toolbar > .toolbar > .toolbar-item > a:hover,
            div.code-toolbar > .toolbar > .toolbar-item > a:focus,
            div.code-toolbar > .toolbar > .toolbar-item > button:hover,
            div.code-toolbar > .toolbar > .toolbar-item > button:focus,
            div.code-toolbar > .toolbar > .toolbar-item > span:hover,
            div.code-toolbar > .toolbar > .toolbar-item > span:focus {
            	color: inherit;
            	text-decoration: none;
            }
        </style>

        <link rel="stylesheet" href="/assets/katex/katex.min.css">
        <link rel="stylesheet" href="/assets/prism/prism-theme-light.css"
              id="prism-light-theme">
        <link rel="stylesheet" href="/assets/prism/prism-theme-dark.css"
              id="prism-dark-theme">
    </head>
    <body>
    <main id="markdown-content"></main>

    <script>
        const handlers = {
            processMediaItems: () => {
                handlers.processCheckboxLists();
                handlers.processImages();
                handlers.processVideos();
                handlers.processAudios();
            },

            processImages: () => {
                document.querySelectorAll('img').forEach(img => {
                    img.setAttribute('loading', 'lazy');
                    let touchStartTime;

                    img.onclick = () => window.imageInterface.onImageClick(img.src);
                    img.oncontextmenu = e => { e.preventDefault(); return false; };
                    img.draggable = false;

                    img.addEventListener('touchstart', () => {
                        touchStartTime = Date.now();
                    });

                    img.addEventListener('touchend', e => {
                        if (Date.now() - touchStartTime >= 500) {
                            e.preventDefault();
                        }
                    });
                });
            },

            processVideos: () => {
                document.querySelectorAll('video').forEach(video => {
                    const currentSrc = video.getAttribute('src');
                    if (currentSrc && !currentSrc.includes('#t=0.1')) {
                        video.setAttribute('src', currentSrc + '#t=0.1');
                    }
                    video.setAttribute('controlsList', 'nodownload');
                });
            },

            processAudios: () => {
                document.querySelectorAll('audio').forEach(audio => {
                    audio.setAttribute('controlsList', 'nodownload');
                });
            },

            processCheckboxLists: () => {
                document.querySelectorAll('li').forEach(li => {
                    if (li.querySelector('input[type="checkbox"]')) {
                        li.style.listStyleType = 'none';
                    }
                });
            },

        };

        function updateMarkdownContent(newHtml) {
            const contentElement = document.getElementById('markdown-content');
            if (contentElement) {
                contentElement.innerHTML = newHtml;
                handlers.processMediaItems();

                if (typeof Prism !== 'undefined') {
                    Prism.highlightAllUnder(contentElement);
                }

                if (typeof mermaid !== 'undefined') {
                    try {
                        mermaid.run({
                            nodes: contentElement.querySelectorAll('.mermaid')
                        });
                    } catch (e) {
                        console.error("Error re-rendering Mermaid diagrams:", e);
                    }
                }
                
                if (typeof renderMathInElement !== 'undefined') {
                    const mathElements = document.querySelectorAll('span.math');
                    mathElements.forEach(function(element) {
                        katex.render(element.textContent, element, {
                            throwOnError: false
                        });
                    });
                }
            }
        }

        document.addEventListener('DOMContentLoaded', () => {
            const lightTheme = document.getElementById('prism-light-theme');
            const darkTheme = document.getElementById('prism-dark-theme');
            const isDarkMode = '{{COLOR_SCHEME}}' === 'dark';
            lightTheme.disabled = isDarkMode;
            darkTheme.disabled = !isDarkMode;

            if (typeof mermaid !== 'undefined') {
                mermaid.initialize({
                    startOnLoad: false,
                    theme: isDarkMode ? 'dark' : 'default',
                    suppressErrorRendering: true
                });
            }
        });
    </script>

    <script src="/assets/mermaid.min.js"></script>
    <script src="/assets/katex/katex.min.js"></script>
    <script src="/assets/katex/auto-render.min.js"></script>
    <script src="/assets/prism/prism.js"></script>

    </body>
    </html>
""".trimIndent()