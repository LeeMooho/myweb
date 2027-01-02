import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { useI18n } from '../../shared/i18n';

export function Home() {
  const {t}=useI18n();
  const [downloads,setDownloads]=useState<Record<string,string>>({});
  useEffect(()=>{let live=true;fetch('/downloads.json').then(r=>r.json()).then(data=>{if(live)setDownloads(data);}).catch(()=>{});return()=>{live=false;};},[]);
  const projects=[
    {tag:'01 / WEB DEVELOPMENT',title:'webTitle',desc:'webDesc',image:'board.png',repo:'myweb',color:'mint'},
    {tag:'02 / ANDROID',title:'mobileTitle',desc:'mobileDesc',image:'mywebmobile.jpg',repo:'mywebmobile',color:'sand'},
    {tag:'03 / GAME DEVELOPMENT',title:'gameTitle',desc:'gameDesc',image:'game.png',repo:'stack-and-Slide',color:'blue'}
  ];
  return <><section className="hero"><div className="hero-copy"><p className="eyebrow"><span className="status-dot"/>{t('heroTag')}</p><h1>{t('heroTitle')}</h1><p className="hero-description">{t('heroText')}</p>
    <Link className="button dark" to="/board-list">{t('explore')} <span>↗</span></Link>
    <div className="hero-note"><span className="line"/>{t('brandLine')}</div></div>
    <div className="hero-art" aria-hidden="true"><div className="art-grid"/><span className="art-label">THE MAKING OF THINGS</span><div className="shape shape-one"/><div className="shape shape-two"/><div className="shape shape-three"/><div className="art-caption"><span>IDEA → REALITY</span><span>↗</span></div></div></section>
    <section className="projects"><div className="section-heading"><h2>{t('selected')}</h2><span>01 — 03</span></div><div className="project-grid">
      {projects.map(p=><article className="project" key={p.repo}><a className={'project-image '+p.color} href={'https://github.com/LeeMooho/'+p.repo} target="_blank" rel="noreferrer"><img src={'/images/'+p.image} alt={t(p.title)} loading="lazy"/><span className="round-arrow">↗</span></a>
        <p className="eyebrow project-tag">{p.tag}</p><h3>{t(p.title)}</h3><p>{t(p.desc)}</p><a className="text-link" href={'https://github.com/LeeMooho/'+p.repo} target="_blank" rel="noreferrer">{t('source')} ↗</a>
        {typeof downloads[p.repo]==='string'&&downloads[p.repo].startsWith('/download/')&&<a className="project-download" href={downloads[p.repo]} download>{t('download')} ↓</a>}</article>)}
    </div></section></>;
}
