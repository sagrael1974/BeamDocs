// BeamDocs — Design system showcase (palette, type, components)

function Swatch({ color, name, value, dark = false, w = 110 }) {
  return (
    <div style={{ width: w }}>
      <div style={{
        height: 80, borderRadius: 10, background: color,
        border: `1px solid ${T.hairlineCool}`,
      }}/>
      <div style={{ fontFamily: T.display, fontSize: 12, fontWeight: 600, color: T.ink, marginTop: 8, letterSpacing: -0.1 }}>{name}</div>
      <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.2, marginTop: 1 }}>{value}</div>
    </div>
  );
}

function SystemBlock({ title, subtitle, children, span = 1 }) {
  return (
    <div style={{
      gridColumn: `span ${span}`,
      background: T.surface, borderRadius: 16,
      border: `1px solid ${T.hairlineCool}`,
      padding: 24,
    }}>
      <div style={{ fontFamily: T.mono, fontSize: 10, color: T.beamDeep, fontWeight: 600, letterSpacing: 0.8, textTransform: 'uppercase' }}>{title}</div>
      {subtitle && <div style={{ fontFamily: T.display, fontSize: 13, color: T.muted, marginTop: 4, lineHeight: 1.4 }}>{subtitle}</div>}
      <div style={{ marginTop: 18 }}>{children}</div>
    </div>
  );
}

function SystemOverview() {
  return (
    <div style={{
      width: '100%', height: '100%', background: T.paper,
      padding: 32, boxSizing: 'border-box',
      fontFamily: T.display, color: T.ink,
      overflow: 'auto',
    }}>
      {/* Header */}
      <div style={{ display: 'flex', alignItems: 'flex-end', justifyContent: 'space-between', gap: 24, marginBottom: 28 }}>
        <div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 10 }}>
            <div style={{
              width: 36, height: 36, borderRadius: 9, background: T.ink, position: 'relative',
              display: 'flex', alignItems: 'center', justifyContent: 'center',
            }}>
              <div style={{
                position: 'absolute', inset: 7, background: T.beam, borderRadius: 4,
                clipPath: 'polygon(0 0, 100% 0, 100% 30%, 55% 100%, 0 100%)',
              }} />
            </div>
            <div style={{ fontFamily: T.mono, fontSize: 11, color: T.beamDeep, fontWeight: 600, letterSpacing: 0.8, textTransform: 'uppercase' }}>
              BeamDocs · Design system
            </div>
          </div>
          <div style={{ fontFamily: T.display, fontSize: 36, fontWeight: 600, color: T.ink, letterSpacing: -1, lineHeight: 1.1, maxWidth: 640 }}>
            Calm paper. Confident ink.<br/>
            One beam of amber.
          </div>
          <div style={{ fontFamily: T.display, fontSize: 14, color: T.muted, marginTop: 12, maxWidth: 580, lineHeight: 1.5 }}>
            A warm, document-grade palette paired with editorial type and a mono accent for metadata. Material 3 patterns, BeamDocs identity.
          </div>
        </div>
        <div style={{ fontFamily: T.mono, fontSize: 11, color: T.muted, letterSpacing: 0.4, textAlign: 'right', lineHeight: 1.8 }}>
          v0.1 · Android<br/>
          412 × 892 px<br/>
          May 2026
        </div>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>

        {/* COLORS */}
        <SystemBlock title="Palette" subtitle="Paper backgrounds, ink text, a single amber accent — the 'beam'." span={2}>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
            <div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.5, textTransform: 'uppercase', marginBottom: 10, fontWeight: 500 }}>Surfaces · warm paper</div>
              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                <Swatch color={T.paper}     name="Paper"     value="#F6F2EA" />
                <Swatch color={T.paperDeep} name="Paper Deep" value="#EFE9DC" />
                <Swatch color={T.paperEdge} name="Paper Edge" value="#E8E2D5" />
                <Swatch color={T.surface}   name="Surface"   value="#FFFFFF" />
                <Swatch color={T.hairlineCool} name="Hairline" value="#E5E8EC" />
              </div>
            </div>
            <div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.5, textTransform: 'uppercase', marginBottom: 10, fontWeight: 500 }}>Ink · text + dark surfaces</div>
              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                <Swatch color={T.ink}        name="Ink"        value="#0F1A23" />
                <Swatch color={T.inkSoft}    name="Ink Soft"   value="#2A3540" />
                <Swatch color={T.muted}      name="Muted"      value="#6B7480" />
                <Swatch color={T.mutedSoft}  name="Muted Soft" value="#9AA3AD" />
              </div>
            </div>
            <div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.5, textTransform: 'uppercase', marginBottom: 10, fontWeight: 500 }}>Beam · signature amber</div>
              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                <Swatch color={T.beam}     name="Beam"      value="#C88A3D" />
                <Swatch color={T.beamDeep} name="Beam Deep" value="#9E6A26" />
                <Swatch color={T.beamSoft} name="Beam Soft" value="#F2E4CC" />
                <Swatch color={T.beamTint} name="Beam Tint" value="#FAF1DF" />
                <Swatch color={T.beamInk}  name="Beam Ink"  value="#5C3D14" />
              </div>
            </div>
            <div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.5, textTransform: 'uppercase', marginBottom: 10, fontWeight: 500 }}>Semantic</div>
              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                <Swatch color={T.success}  name="Success" value="#3E7C5F" />
                <Swatch color={T.danger}   name="Danger"  value="#B14B3C" />
                <Swatch color={T.info}     name="Info"    value="#3E6280" />
              </div>
            </div>
          </div>
        </SystemBlock>

        {/* TYPOGRAPHY */}
        <SystemBlock title="Typography" subtitle="Instrument Sans for display + UI · JetBrains Mono for metadata, sizes, IDs.">
          <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
            <div>
              <div style={{ fontFamily: T.display, fontSize: 38, fontWeight: 600, color: T.ink, letterSpacing: -1, lineHeight: 1.05 }}>Documents</div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3, marginTop: 4 }}>Display / 38 · 600 · -1</div>
            </div>
            <div>
              <div style={{ fontFamily: T.display, fontSize: 22, fontWeight: 600, color: T.ink, letterSpacing: -0.5 }}>50 documents</div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3, marginTop: 4 }}>Heading / 22 · 600 · -0.5</div>
            </div>
            <div>
              <div style={{ fontFamily: T.display, fontSize: 15, fontWeight: 600, color: T.ink, letterSpacing: -0.1 }}>Invoice_Amazon_Mar.pdf</div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3, marginTop: 4 }}>Title / 15 · 600 · -0.1</div>
            </div>
            <div>
              <div style={{ fontFamily: T.display, fontSize: 13, fontWeight: 500, color: T.inkSoft }}>Open document and review</div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3, marginTop: 4 }}>Body / 13 · 500</div>
            </div>
            <div>
              <div style={{ fontFamily: T.mono, fontSize: 12, color: T.muted, letterSpacing: 0.3 }}>3 pages · 421 KB · Mar 12, 2026</div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3, marginTop: 4 }}>Mono / 12 · 400 · 0.3</div>
            </div>
            <div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.beamDeep, fontWeight: 600, letterSpacing: 0.8, textTransform: 'uppercase' }}>BEAMDOCS PRO</div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3, marginTop: 4 }}>Eyebrow / 10 · 600 · 0.8 · UPPER</div>
            </div>
          </div>
        </SystemBlock>

        {/* BUTTONS */}
        <SystemBlock title="Buttons" subtitle="Filled (ink + beam) · Outline · Text · Icon">
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
              <div style={{ height: 44, padding: '0 18px', borderRadius: 12, background: T.ink, color: T.paper, display: 'inline-flex', alignItems: 'center', gap: 6, fontFamily: T.display, fontSize: 14, fontWeight: 600 }}>
                <Icon name="scan" size={16} color={T.beam} stroke={2}/> Start scan
              </div>
              <div style={{ height: 44, padding: '0 18px', borderRadius: 12, background: T.beam, color: T.ink, display: 'inline-flex', alignItems: 'center', gap: 6, fontFamily: T.display, fontSize: 14, fontWeight: 600 }}>
                <Icon name="check" size={16} color={T.ink} stroke={2.5}/> Apply 7
              </div>
            </div>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
              <div style={{ height: 40, padding: '0 16px', borderRadius: 10, background: T.surface, border: `1px solid ${T.hairlineCool}`, color: T.ink, display: 'inline-flex', alignItems: 'center', gap: 6, fontFamily: T.display, fontSize: 13, fontWeight: 600 }}>
                <Icon name="folder" size={14} color={T.ink}/> Move
              </div>
              <div style={{ height: 40, padding: '0 16px', borderRadius: 10, background: T.paperDeep, color: T.inkSoft, display: 'inline-flex', alignItems: 'center', gap: 6, fontFamily: T.display, fontSize: 13, fontWeight: 500 }}>
                <Icon name="edit" size={14} color={T.inkSoft}/> Change
              </div>
              <div style={{ height: 40, padding: '0 16px', color: T.beam, display: 'inline-flex', alignItems: 'center', gap: 4, fontFamily: T.display, fontSize: 13, fontWeight: 600 }}>
                See all <Icon name="chev-r" size={14} color={T.beam}/>
              </div>
            </div>
            <div style={{ display: 'flex', gap: 6 }}>
              {['search', 'share', 'more-v', 'trash', 'edit'].map(n => (
                <div key={n} style={{ width: 40, height: 40, borderRadius: '50%', display: 'flex', alignItems: 'center', justifyContent: 'center', background: T.paperDeep }}>
                  <Icon name={n} size={18} color={T.ink}/>
                </div>
              ))}
            </div>
            {/* FAB */}
            <div style={{ display: 'flex', gap: 12, alignItems: 'center' }}>
              <div style={{ width: 56, height: 56, borderRadius: 16, background: T.beam, display: 'flex', alignItems: 'center', justifyContent: 'center', boxShadow: '0 8px 20px rgba(200,138,61,.40)' }}>
                <Icon name="scan" size={24} color={T.ink} stroke={2.2}/>
              </div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, letterSpacing: 0.3 }}>FAB · primary scan action</div>
            </div>
          </div>
        </SystemBlock>

        {/* CARDS */}
        <SystemBlock title="Cards" subtitle="Document, folder, suggestion — all on warm paper.">
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {/* doc card */}
            <div style={{ display: 'flex', alignItems: 'center', gap: 12, padding: 12, background: T.surface, border: `1px solid ${T.hairlineCool}`, borderRadius: 12 }}>
              <DocThumb w={40} h={52} type="invoice" pages={3}/>
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontFamily: T.display, fontSize: 13, fontWeight: 600, color: T.ink, letterSpacing: -0.1 }}>Invoice_Amazon_Mar.pdf</div>
                <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginTop: 4 }}>
                  <TypeBadge type="Invoice"/>
                  <span style={{ fontFamily: T.mono, fontSize: 10, color: T.muted }}>3 pages · 421 KB</span>
                </div>
              </div>
            </div>
            {/* folder card */}
            <div style={{ width: 160, padding: 14, background: T.surface, border: `1px solid ${T.hairlineCool}`, borderRadius: 12 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <div style={{ width: 32, height: 32, borderRadius: 8, background: `${T.beam}1A`, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                  <Icon name="folder-fill" size={18} color={T.beam}/>
                </div>
                <Icon name="chev-r" size={14} color={T.mutedSoft}/>
              </div>
              <div style={{ fontFamily: T.display, fontSize: 14, fontWeight: 600, color: T.ink, marginTop: 12 }}>Receipts</div>
              <div style={{ fontFamily: T.mono, fontSize: 10, color: T.muted, marginTop: 2 }}>24 files · 4.2 MB</div>
            </div>
            {/* dark suggestion card */}
            <div style={{ display: 'flex', alignItems: 'center', gap: 12, padding: 12, background: T.ink, borderRadius: 12 }}>
              <div style={{ width: 30, height: 30, borderRadius: 8, background: 'rgba(200,138,61,.18)', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                <Icon name="sparkles" size={16} color={T.beam} fill/>
              </div>
              <div style={{ flex: 1 }}>
                <div style={{ fontFamily: T.display, fontSize: 12, fontWeight: 600, color: T.paper }}>Suggested folder</div>
                <div style={{ fontFamily: T.mono, fontSize: 10, color: 'rgba(246,242,234,.55)', marginTop: 2 }}>Invoices · 98%</div>
              </div>
              <div style={{ height: 26, padding: '0 10px', borderRadius: 999, background: T.beam, color: T.ink, fontFamily: T.display, fontSize: 11, fontWeight: 600, display: 'flex', alignItems: 'center' }}>Move</div>
            </div>
          </div>
        </SystemBlock>

        {/* CHIPS + TABS */}
        <SystemBlock title="Chips & tabs" subtitle="Filters, modes, badges. Underline tabs with beam accent.">
          <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              <Chip active>Auto</Chip>
              <Chip>Manual</Chip>
              <Chip>Multi-page</Chip>
              <Chip>ID Card</Chip>
            </div>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              <Chip icon="sort" tone="outline">Sort: Date</Chip>
              <Chip icon="star" tone="outline">Starred</Chip>
              <Chip icon="tag" tone="outline">Tagged</Chip>
              <Chip tone="beam" icon="sparkles">Auto-sorted</Chip>
            </div>
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              <TypeBadge type="Invoice"/>
              <TypeBadge type="Receipt"/>
              <TypeBadge type="ID"/>
              <TypeBadge type="Contract"/>
              <TypeBadge type="Letter"/>
            </div>
            <div>
              <div style={{ display: 'flex', gap: 24, borderBottom: `1px solid ${T.hairline}`, paddingTop: 4 }}>
                {['All', 'Folders', 'Tags', 'Recent'].map((t, i) => (
                  <div key={t} style={{ padding: '8px 0 12px', position: 'relative' }}>
                    <div style={{ fontFamily: T.display, fontSize: 13, fontWeight: i === 0 ? 600 : 500, color: i === 0 ? T.ink : T.muted }}>{t}</div>
                    {i === 0 && <div style={{ position: 'absolute', bottom: -1, left: 0, right: 0, height: 2, background: T.beam, borderRadius: 1 }}/>}
                  </div>
                ))}
              </div>
            </div>
          </div>
        </SystemBlock>

        {/* BOTTOM NAV + FAB */}
        <SystemBlock title="Bottom navigation" subtitle="Material-3 pill selection, beam tint on active.">
          <div style={{ background: T.paper, borderRadius: 12, border: `1px solid ${T.hairlineCool}`, overflow: 'hidden' }}>
            <BottomNav active="home"/>
          </div>
        </SystemBlock>

        {/* DIALOG + SHEET */}
        <SystemBlock title="Dialog & sheet" subtitle="Confirm + bottom sheet patterns.">
          <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
            {/* Dialog */}
            <div style={{ width: 240, background: T.surface, borderRadius: 14, border: `1px solid ${T.hairlineCool}`, padding: 18, boxShadow: '0 10px 30px rgba(15,26,35,.08)' }}>
              <div style={{ fontFamily: T.display, fontSize: 15, fontWeight: 600, color: T.ink, letterSpacing: -0.1 }}>Delete 3 files?</div>
              <div style={{ fontFamily: T.display, fontSize: 12, color: T.muted, marginTop: 6, lineHeight: 1.4 }}>
                Files will be moved to Trash for 30 days, then permanently deleted.
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8, marginTop: 16 }}>
                <div style={{ height: 34, padding: '0 14px', display: 'flex', alignItems: 'center', fontFamily: T.display, fontSize: 13, fontWeight: 600, color: T.inkSoft }}>Cancel</div>
                <div style={{ height: 34, padding: '0 14px', borderRadius: 8, background: T.danger, color: '#fff', display: 'flex', alignItems: 'center', fontFamily: T.display, fontSize: 13, fontWeight: 600 }}>Delete</div>
              </div>
            </div>
            {/* Sheet */}
            <div style={{ width: 240, background: T.surface, borderRadius: '14px 14px 0 0', border: `1px solid ${T.hairlineCool}`, borderBottom: 'none', padding: '12px 0 18px', position: 'relative' }}>
              <div style={{ width: 32, height: 4, background: T.paperEdge, borderRadius: 2, margin: '0 auto 14px' }}/>
              <div style={{ padding: '0 18px', fontFamily: T.display, fontSize: 14, fontWeight: 600, color: T.ink, marginBottom: 6 }}>Move to folder</div>
              <div style={{ padding: '0 6px' }}>
                {[{ n: 'Invoices', c: T.info }, { n: 'Receipts', c: T.beam }, { n: 'Contracts', c: T.inkSoft }].map((f, i) => (
                  <div key={i} style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '8px 12px', borderRadius: 8 }}>
                    <div style={{ width: 24, height: 24, borderRadius: 6, background: `${f.c}1A`, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                      <Icon name="folder-fill" size={14} color={f.c}/>
                    </div>
                    <span style={{ fontFamily: T.display, fontSize: 13, fontWeight: 500, color: T.ink, flex: 1 }}>{f.n}</span>
                    {i === 0 && <Icon name="check" size={14} color={T.beam} stroke={2.5}/>}
                  </div>
                ))}
              </div>
            </div>
          </div>
        </SystemBlock>

        {/* PRINCIPLES */}
        <SystemBlock title="Why this fits a PDF-scanner app" subtitle="Design rationale — printable, in plain words." span={2}>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr 1fr', gap: 16 }}>
            {[
              { h: 'Paper-on-paper', b: 'Warm off-white background mirrors the documents users scan. Files feel at home; the app feels like a desk, not a dashboard.' },
              { h: 'Ink, not navy', b: 'A near-black with a slight cool cast reads as confident and document-grade — adjacent to Notion, distinct from Banking blue.' },
              { h: 'One amber beam', b: 'The accent references the scanner light. A single signature color keeps the surface calm and the CTAs unambiguous.' },
              { h: 'Mono for metadata', b: 'Sizes, dates, page counts and confidence percentages live in JetBrains Mono — a quiet nod to the "file system" nature of the app.' },
            ].map((p, i) => (
              <div key={i}>
                <div style={{ fontFamily: T.mono, fontSize: 11, color: T.beamDeep, fontWeight: 600, letterSpacing: 0.5, textTransform: 'uppercase', marginBottom: 8 }}>0{i + 1}</div>
                <div style={{ fontFamily: T.display, fontSize: 16, fontWeight: 600, color: T.ink, letterSpacing: -0.2, marginBottom: 6 }}>{p.h}</div>
                <div style={{ fontFamily: T.display, fontSize: 13, color: T.muted, lineHeight: 1.45 }}>{p.b}</div>
              </div>
            ))}
          </div>
        </SystemBlock>

      </div>
    </div>
  );
}

Object.assign(window, { SystemOverview });
