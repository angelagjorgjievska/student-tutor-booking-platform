import { useState, useEffect } from 'react'
import Header from '../../../shared/layout/Header.jsx'
import Hero from '../components/Hero.jsx'
import FeaturedTutors from "../components/FeaturedTutors.jsx"
import HowItWorks from "../components/HowItWorks.jsx"
import Testimonials from "../components/Testimonials.jsx"
import CallToAction from "../components/CallToAction.jsx"
import Footer from "../../../shared/layout/Footer.jsx"
import { formatNumber, formatRating } from "../../../shared/utils/formatters.js"
import { requestPublic } from '../../../shared/services/apiClient.js'
import { useLocation, useNavigate } from 'react-router-dom'


function App() {
    const [searchTerm, setSearchTerm] = useState('')
    const [stats, setStats] = useState(null)
    const [statsStatus, setStatsStatus] = useState('loading')
    const { hash, key } = useLocation()
    const navigate = useNavigate()


    function handleSearch(event) {
        event.preventDefault()

        const trimmedSearch = searchTerm.trim()

        if (!trimmedSearch) return

        const params = new URLSearchParams({
            search: trimmedSearch,
        })

        navigate(`/find-tutors?${params.toString()}`)
    }

    function handleSearchChange(event) {
        setSearchTerm(event.target.value)
    }

    useEffect(() => {
        const controller = new AbortController()

        async function loadStats() {
            try {
                const data = await requestPublic({
                    url: '/platform/stats',
                    signal: controller.signal,
                }, {
                    failed: 'Failed to load statistics.',
                })

                if (controller.signal.aborted) return

                setStats(data)
                setStatsStatus('success')
            } catch {
                if (controller.signal.aborted) return

                setStatsStatus('error')
            }
        }

        void loadStats()

        return () => controller.abort()
    }, [])

    const homepageStats = [
        {
            value: `${formatNumber(stats?.activeTutors)}+`,
            label: 'Active Tutors',
        },
        {
            value: `${formatNumber(stats?.subjects)}+`,
            label: 'Subjects',
        },
        {
            value: `${formatNumber(stats?.completedSessions)}+`,
            label: 'Completed sessions',
        },
        {
            value: formatRating(stats?.averageRating),
            label: 'Average Rating',
            showStar: true,
        },
    ]

    const heroBadgeText = `${stats?.activeTutors ?? 0}+ verified tutors · Every subject covered`

    useEffect(() => {
        if (hash !== '#how-it-works') return

        document.getElementById('how-it-works')?.scrollIntoView({
            behavior: 'smooth',
            block: 'start',
        })
    }, [hash, key])

    return(
        <>
            <Header />
            <Hero
                searchTerm={searchTerm}
                handleSearchChange={handleSearchChange}
                handleSearch={handleSearch}
                statsItems={homepageStats}
                badgeText={heroBadgeText}
                statsStatus={statsStatus}
            />
            <FeaturedTutors />
            <HowItWorks />
            <Testimonials />
            <CallToAction />
            <Footer />
        </>
    )
}
export default App
