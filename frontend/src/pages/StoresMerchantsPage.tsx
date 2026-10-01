import { countryStores, merchants } from "../data/preownedMarkets";

export function StoresMerchantsPage() {
  return (
    <main className="markets-page">
      <nav className="topbar" aria-label="Navegación principal">
        <a className="brand" href="/home">
          SOS / AUTOMATISMO
        </a>
        <div className="nav-meta">
          <span>PREOWNED SUPPORT</span>
          <a href="/home">VOLVER AL DIRECTORIO</a>
        </div>
      </nav>

      <header className="markets-hero">
        <div>
          <span className="eyebrow">System reference / PRO</span>
          <h1>
            Stores &amp;
            <br />
            merchants
          </h1>
        </div>
        <div className="markets-intro">
          <p>
            Referencia operativa de merchants y Store IDs de PreOwned en
            producción.
          </p>
          <span>03 MERCHANTS / {countryStores.length} STORES</span>
        </div>
      </header>

      <section className="markets-section" aria-labelledby="merchants-title">
        <header className="section-heading">
          <span>01</span>
          <h2 id="merchants-title">MERCHANTS OPERATIVOS</h2>
          <span>PRO</span>
        </header>
        <div className="merchant-grid">
          {merchants.map((merchant, index) => (
            <article className="merchant-card" key={merchant.code}>
              <div className="merchant-card-top">
                <span>01.{index + 1}</span>
                <strong>{merchant.code}</strong>
              </div>
              <h3>{merchant.name}</h3>
              <dl>
                <div>
                  <dt>MERCHANT ID</dt>
                  <dd>{merchant.merchantId}</dd>
                </div>
                <div>
                  <dt>EXTERNAL ID</dt>
                  <dd>{merchant.externalId}</dd>
                </div>
              </dl>
              <p>{merchant.countries.join(" · ")}</p>
            </article>
          ))}
        </div>
        <aside className="markets-note">
          <span>NOTA OPERATIVA</span>
          <p>
            EK agrupa los países de los antiguos merchants FR y EL. Los informes
            históricos todavía pueden referenciar M2 y M750.
          </p>
        </aside>
      </section>

      <section className="markets-section" aria-labelledby="stores-title">
        <header className="section-heading">
          <span>02</span>
          <h2 id="stores-title">STORE IDS POR PAÍS</h2>
          <span>MERCHANT_STORE.EXTERNAL_ID</span>
        </header>
        <div
          className="stores-table"
          role="table"
          aria-label="Store IDs por país"
        >
          <div className="stores-table-head" role="row">
            <span role="columnheader">STORE ID</span>
            <span role="columnheader">ISO</span>
            <span role="columnheader">PAÍS</span>
            <span role="columnheader">MERCHANT</span>
          </div>
          {countryStores.map((store) => {
            const merchant = merchants.find(
              (item) => item.code === store.merchantCode,
            );
            return (
              <div className="stores-table-row" role="row" key={store.storeId}>
                <strong role="cell" data-label="STORE ID">
                  {store.storeId}
                </strong>
                <span role="cell" data-label="ISO">
                  {store.iso}
                </span>
                <span role="cell" data-label="PAÍS">
                  {store.country}
                </span>
                <span role="cell" data-label="MERCHANT">
                  M{merchant?.merchantId} / {store.merchantCode}
                </span>
              </div>
            );
          })}
        </div>
      </section>

      <footer className="page-footer">
        <span>SOS AUTOMATISMO</span>
        <span>INDITEX / PREOWNED</span>
        <span>2026</span>
      </footer>
    </main>
  );
}
