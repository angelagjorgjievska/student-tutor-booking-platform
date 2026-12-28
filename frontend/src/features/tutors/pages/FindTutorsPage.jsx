import Header from '../../../shared/layout/Header.jsx'
import Footer from '../../../shared/layout/Footer.jsx'
import './FindTutorsPage.css'
import { useState, useEffect } from 'react'
import { requestPublic } from '../../../shared/services/apiClient.js'
import { getApprovedSubjects } from '../../subjects/api/subjectApi.js'
import TutorCard from '../components/TutorCard.jsx'
import Select from 'react-select'
import { getAvailabilityDates } from '../../availability/utils/availability.js'
import { RotateCcw, ChevronDown, X } from 'lucide-react'
import PriceRangeFilter from '../components/PriceRangeFilter.jsx'
import Pagination from "../../../shared/components/Pagination.jsx";
import { useSearchParams } from 'react-router-dom'
import useSavedTutors from '../hooks/useSavedTutors.js'

function FindTutorsPage() {
    const [searchParams] = useSearchParams()
    const { savedTutors, savedStatus, savedError, updatingTutorIds, handleToggleSavedTutor, } = useSavedTutors()

    const initialSearch = (searchParams.get('search') ?? '').trim()

    const [searchTerm, setSearchTerm] = useState(initialSearch)
    const [debouncedSearch, setDebouncedSearch] = useState(initialSearch)
    const [sort, setSort] = useState('topRated')
    const [tutors, setTutors] = useState([])
    const [totalElements, setTotalElements] = useState(0)
    const [tutorsStatus, setTutorStatus] = useState('loading')
    const [tutorsRetry, setTutorsRetry] = useState(0)
    const [subjects, setSubjects] = useState([])
    const [subjectsStatus, setSubjectStatus] = useState('loading')
    const [subjectId, setSubjectId] = useState('')
    const [minRating, setMinRating] = useState('')
    const [minPrice, setMinPrice] = useState('')
    const [maxPrice, setMaxPrice] = useState('')
    const [debouncedPrices, setDebouncedPrices] = useState({
        min: '',
        max: '',
    })
    const [availability, setAvailability] = useState([])
    const [page, setPage] = useState(0)
    const [totalPages, setTotalPages] = useState(0)
    const [filtersOpen, setFiltersOpen] = useState(false)


    let priceError = ''

    if (
        (minPrice !== '' && (!Number.isFinite(Number(minPrice)) || Number(minPrice) <0 )) ||
        (maxPrice !== '' && (!Number.isFinite(Number(maxPrice)) || Number(maxPrice) <0 ))
    ) {
        priceError = 'Enter a valid price of 0 or more.'
    } else if (
        minPrice !== '' &&
        maxPrice !== '' &&
        Number(minPrice) > Number(maxPrice)
    ) {
        priceError = 'Minimum price cannot exceed maximum price.'
    }

    useEffect(() => {
        const trimmedSearch = searchTerm.trim()

        if (trimmedSearch === debouncedSearch) {
            return
        }

        const timer = setTimeout(() => {
            setPage(0)
            setDebouncedSearch(trimmedSearch)
        }, 400)

        return () => clearTimeout(timer)
    }, [searchTerm, debouncedSearch])

    useEffect(() => {
        if (
            minPrice === debouncedPrices.min &&
            maxPrice === debouncedPrices.max
        ) {
            return
        }

        const timer = setTimeout(() => {
            setPage(0)
            setDebouncedPrices({
                min: minPrice,
                max: maxPrice,
            })
        }, 400)

        return () => clearTimeout(timer)
    }, [minPrice, maxPrice, debouncedPrices])

    useEffect(() => {
        const controller = new AbortController()

        // eslint-disable-next-line react-hooks/set-state-in-effect
        setTutorStatus('loading')

        if (priceError) {
            setTutorStatus('invalid')
            return
        }

        const params = new URLSearchParams({
            page: String(page),
            size: '12',
            sort,
        })

        if (debouncedSearch) {
            params.set('search', debouncedSearch)
        }

        if (subjectId) {
            params.set('subjectId', subjectId)
        }

        if (minRating) {
            params.set('minRating', minRating)
        }

        if (debouncedPrices.min !== '') {
            params.set('minPrice', debouncedPrices.min)
        }

        if (debouncedPrices.max !== '') {
            params.set('maxPrice', debouncedPrices.max)
        }

        getAvailabilityDates(availability).forEach((date) => {
            params.append('availabilityDates', date)
        })

        async function loadTutors() {
            try {
                const data = await requestPublic({
                    url: '/tutors',
                    params,
                    signal: controller.signal,
                }, {
                    failed: 'Failed to load tutors.',
                })

                if (controller.signal.aborted) return

                if (
                    !Array.isArray(data?.content) ||
                    !Number.isSafeInteger(data?.totalElements) ||
                    !Number.isSafeInteger(data?.totalPages)
                ) {
                    throw new Error('The server returned an invalid tutor list.')
                }

                setTutors(data.content)
                setTotalElements(data.totalElements)
                setTotalPages(data.totalPages)
                setTutorStatus('success')
            } catch {
                if (controller.signal.aborted) return

                setTutorStatus('error')
            }
        }

        void loadTutors()

        return () => controller.abort()
    }, [
        sort,
        debouncedSearch,
        subjectId,
        minRating,
        debouncedPrices,
        priceError,
        availability,
        page,
        tutorsRetry,
    ])

    useEffect(() => {
        const controller = new AbortController()

        getApprovedSubjects(controller.signal)
            .then((data) => {
                if (controller.signal.aborted) return

                setSubjects(data)
                setSubjectStatus('success')
            })
            .catch(() => {
                if (controller.signal.aborted) return

                setSubjectStatus('error')
            })

        return () => controller.abort()
    }, [])

    const subjectOptions = subjects
        .map((subject) => ({
        value: String(subject.id),
        label: subject.name,
    }))
        .sort((a, b) => a.label.localeCompare(b.label))


    const selectedSubject = subjectOptions.find(
        (option) => option.value === subjectId
    )

    const availabilityOptions = [
        { value: 'today', label: 'Today' },
        { value: 'tomorrow', label: 'Tomorrow' },
        { value: 'week', label: 'This week' },
        { value: 'nextWeek', label: 'Next week' },
    ]

    const activeFilters = []

    if(selectedSubject) {
        activeFilters.push({
            id: 'subject',
            label: selectedSubject.label
        })
    }

    if (minRating) {
        activeFilters.push({
            id: 'rating',
            label: `${minRating} stars & up`,
        })
    }

    if (minPrice !== '' || maxPrice !== '') {
        activeFilters.push({
            id: 'price',
            label: maxPrice === ''
                ? `Price: $${minPrice}+`
                : `Price: $${minPrice || '0'}–$${maxPrice}`,
        })
    }

    availabilityOptions.forEach((option) => {
        if (availability.includes(option.value)) {
            activeFilters.push({
                id: `availability-${option.value}`,
                label: option.label,
            })
        }
    })




    function handleAvailabilityChange(value) {
        setPage(0)

        setAvailability((previous) =>
            previous.includes(value)
                ? previous.filter((item) => item !== value)
                : [...previous, value]
        )
    }


    function handleResetFilters() {
        setPage(0)
        setSearchTerm('')
        setDebouncedSearch('')
        setSubjectId('')
        setMinRating('')
        setMinPrice('')
        setMaxPrice('')
        setDebouncedPrices({ min: '', max: '' })
        setAvailability([])
        setSort('topRated')
    }

    function handlePriceChange(minimum, maximum) {
        setMinPrice(minimum)
        setMaxPrice(maximum)
    }

    function handleRemoveFilter(filterId) {
        setPage(0)

        if (filterId === 'subject') {
            setSubjectId('')
        } else if (filterId === 'rating') {
            setMinRating('')
        } else if (filterId === 'price') {
            setMinPrice('')
            setMaxPrice('')
            setDebouncedPrices({ min: '', max: '' })
        } else if (filterId.startsWith('availability-')) {
            const value = filterId.slice('availability-'.length)

            setAvailability((previous) =>
                previous.filter((item) => item !== value)
            )
        }
    }

    return (
        <>
            <Header />

            <main className="page-shell">
                <div className="find-tutors-heading">
                    <h1>Find Tutors</h1>
                    <p>Search and filter tutors by subject, price, rating, and availability.</p>
                </div>

                <div className="tutor-list-layout">
                    <button
                        type="button"
                        className="filters-toggle"
                        aria-expanded={filtersOpen}
                        aria-controls="tutor-filters"
                        onClick={() => setFiltersOpen((previous) => !previous)}
                    >
                        <span>Filters</span>
                        <ChevronDown size={18} aria-hidden="true" />
                    </button>

                    <aside
                        id="tutor-filters"
                        className={`tutor-filters ${filtersOpen ? '' : 'is-collapsed'}`}
                    >
                        <h2>Filters</h2>
                        <div className="filter-field">
                            <label htmlFor="subject-filter">Subjects</label>

                            <Select
                                inputId="subject-filter"
                                options={subjectOptions}
                                value={
                                    subjectOptions.find((option) => option.value === subjectId)
                                    ?? null
                                }
                                onChange={(option) => {
                                    setSubjectId(option ? option.value : '')
                                    setPage(0)
                                }}
                                placeholder="Search subject..."
                                isSearchable
                                isClearable
                                isLoading={subjectsStatus === 'loading'}
                                isDisabled={subjectsStatus !== 'success'}
                                maxMenuHeight={200}
                                noOptionsMessage={() => 'No subjects found'}
                            />
                        </div>

                        {subjectsStatus === 'error' && (
                            <p role="alert">Unable to load subjects.</p>
                        )}

                        <PriceRangeFilter
                            minPrice={minPrice}
                            maxPrice={maxPrice}
                            onPriceChange={handlePriceChange}
                        />

                        {priceError && (
                            <p role="alert">{priceError}</p>
                        )}

                        <label className="filter-field">
                            <span>Minimum rating</span>

                            <select
                                value={minRating}
                                onChange={(event) => {
                                    setMinRating(event.target.value)
                                    setPage(0)
                                }}

                            >
                                <option value="">Any rating</option>
                                <option value="3">3 stars & up</option>
                                <option value="4">4 stars & up</option>
                                <option value="4.5">4.5 stars & up</option>
                            </select>
                        </label>

                      <div className="filter-field">
                          <span>Availability</span>

                          {availabilityOptions.map((option) => (
                              <label key={option.value} className="availability-option">
                                  <input
                                    type="checkbox"
                                    checked={availability.includes(option.value)}
                                    onChange={() => handleAvailabilityChange(option.value)}
                                  />
                                  <span>{option.label}</span>

                              </label>
                          ))
                          }

                      </div>

                        <button
                            type="button"
                            className="reset-filters"
                            onClick={handleResetFilters}
                        >
                            <RotateCcw size={16} aria-hidden="true" />
                            <span>Reset filters</span>
                        </button>

                    </aside>

                    <div className="tutor-results">
                        <div className="tutor-list-toolbar">
                            <input
                                className="tutor-search"
                                type="text"
                                aria-label="Search tutors"
                                placeholder="Search tutors..."
                                value={searchTerm}
                                onChange={(event) => setSearchTerm(event.target.value)}
                            />

                            <label className="tutor-sort">
                                <span>Sort by:</span>
                                <div className="sort-control">
                                    <select
                                        value={sort}
                                        onChange={(event) => {
                                            setSort(event.target.value)
                                            setPage(0)
                                        }}
                                    >
                                        <option value="topRated">Top Rated</option>
                                        <option value="priceAsc">Lowest price</option>
                                        <option value="priceDesc">Highest price</option>
                                        <option value="mostReviews">Most reviews</option>
                                    </select>

                                    <ChevronDown
                                        className="sort-arrow"
                                        size={16}
                                        aria-hidden="true"
                                    />
                                </div>
                            </label>
                        </div>

                        {activeFilters.length > 0 && (
                            <div className="active-filters" aria-label="Active filters">
                                {activeFilters.map((filter) => (
                                    <span key={filter.id}>
                                        {filter.label}
                                        <button
                                            type="button"
                                            aria-label={`Remove ${filter.label} filter`}
                                            title={`Remove ${filter.label} filter`}
                                            onClick={() => handleRemoveFilter(filter.id)}
                                        >
                                            <X size={14} aria-hidden="true" />
                                        </button>
                                    </span>
                                ))}
                            </div>
                        )}

                        {savedError && (
                            <p className="saved-tutor-error" role="alert">
                                {savedError}
                            </p>
                        )}

                        {tutorsStatus === 'loading' && (
                            <p>Loading tutors...</p>
                        )}

                        {tutorsStatus === 'error' && (
                            <div role="alert">
                                <p>Unable to load tutors. Please try again.</p>
                                <button type="button" onClick={() => setTutorsRetry((value) => value + 1)}>
                                    Try again
                                </button>
                            </div>
                        )}

                        {tutorsStatus === 'success' && (
                            <>
                                {totalElements > 0 && (
                                    <p>
                                        {totalElements}{' '}
                                        {totalElements === 1 ? 'tutor' : 'tutors'} found
                                    </p>
                                )}

                                {tutors.length === 0 ? (
                                    <div>
                                        <p>No tutors found.</p>
                                        {(activeFilters.length > 0 || debouncedSearch) && (
                                            <button type="button" className="reset-filters" onClick={handleResetFilters}>
                                                <RotateCcw size={16} aria-hidden="true" />
                                                Clear filters and search
                                            </button>
                                        )}
                                    </div>
                                ) : (
                                    <div className="tutor-list-grid">
                                        {tutors.map((tutor) => (
                                            <TutorCard
                                                key={tutor.id}
                                                tutor={tutor}
                                                selectedSubjectId={subjectId}
                                                isSaved={savedTutors.some(
                                                    (saved) => saved.id === tutor.id
                                                )}
                                                isSaving={updatingTutorIds.includes(tutor.id)}
                                                saveDisabled={
                                                    savedStatus !== 'success' ||
                                                    updatingTutorIds.includes(tutor.id)
                                                }
                                                onToggleSave={() => handleToggleSavedTutor(tutor)}
                                            />
                                        ))}
                                    </div>
                                )}
                            </>
                        )}

                        <Pagination
                            page={page}
                            totalPages={totalPages}
                            onPageChange={setPage}
                            disabled={tutorsStatus !== 'success'}
                        />
                    </div>
                </div>
            </main>

            <Footer />
        </>
    )

}


export default FindTutorsPage
