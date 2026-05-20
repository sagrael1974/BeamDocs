// BeamDocs — main canvas app
// Mounts DesignCanvas with two sections:
//   1) Design system overview (wide artboard)
//   2) Six Android screens side-by-side

function PhoneScreen({ children }) {
  return (
    <AndroidDevice width={380} height={780}>
      <div style={{ height: '100%', overflow: 'hidden', background: T.paper, display: 'flex', flexDirection: 'column' }}>
        {children}
      </div>
    </AndroidDevice>
  );
}

function App() {
  return (
    <DesignCanvas>
      <DCSection id="system" title="Design system" subtitle="Palette, type, components — the language behind BeamDocs">
        <DCArtboard id="ds-overview" label="System overview" width={1280} height={1500}>
          <SystemOverview />
        </DCArtboard>
      </DCSection>

      <DCSection id="screens" title="Screens" subtitle="Six key screens of the BeamDocs Android app">
        <DCArtboard id="home"    label="01 · Home / Dashboard" width={380} height={780}>
          <PhoneScreen><HomeScreen /></PhoneScreen>
        </DCArtboard>
        <DCArtboard id="scan"    label="02 · Scan / Camera" width={380} height={780}>
          <PhoneScreen><ScanScreen /></PhoneScreen>
        </DCArtboard>
        <DCArtboard id="doc"     label="03 · Document detail" width={380} height={780}>
          <PhoneScreen><DocDetailScreen /></PhoneScreen>
        </DCArtboard>
        <DCArtboard id="files"   label="04 · Files (multi-select)" width={380} height={780}>
          <PhoneScreen><FilesScreen /></PhoneScreen>
        </DCArtboard>
        <DCArtboard id="smart"   label="05 · Smart Sort" width={380} height={780}>
          <PhoneScreen><SmartScreen /></PhoneScreen>
        </DCArtboard>
        <DCArtboard id="paywall" label="06 · Upgrade to Pro" width={380} height={780}>
          <PhoneScreen><PaywallScreen /></PhoneScreen>
        </DCArtboard>
      </DCSection>
    </DesignCanvas>
  );
}

ReactDOM.createRoot(document.getElementById('app')).render(<App />);
