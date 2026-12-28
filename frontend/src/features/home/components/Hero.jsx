import Stats from './Stats.jsx';

function Hero({searchTerm, handleSearchChange, handleSearch, statsItems, badgeText, statsStatus}) {
    return (
        <main id="find-tutors" className="hero-section">
            <div className="hero">
                {statsStatus === 'success' && (
                    <div className="hero-badge">
                        {badgeText}
                    </div>
                )}

                <h1>
                    Learn from the best,
                    <span>one session at a time.</span>
                </h1>
                <p className="hero-text">Book 1-on-1 sessions with expert tutors in any subject. Flexible scheduling, real results, satisfaction guaranteed.</p>

                <form className="search-form" onSubmit={handleSearch}>
                    <label className="sr-only" htmlFor="hero-search">
                        Search tutors
                    </label>
                    <input
                        id="hero-search"
                        type="search"
                        placeholder="Subject, tutor name, or topic..."
                        value={searchTerm}
                        onChange={handleSearchChange}
                    />
                    <button type="submit">Search</button>
                </form>
                <Stats items={statsItems} status={statsStatus}/>
            </div>
        </main>
    )
}

export default Hero;
