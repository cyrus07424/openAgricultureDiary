/**
 * Form submission loading modal to prevent double-clicking
 * Shows appropriate loading messages based on form action
 * Now supports internationalization through data attributes
 */
(function() {
    'use strict';
    
    // Default loading messages - these will be overridden by data attributes from server
    const defaultLoadingMessages = {
        // Crop management
        '/crops': 'Creating crop...',
        '/crops/': 'Updating crop...',
        '/delete': 'Deleting...',
        
        // Field management  
        '/fields': 'Creating field...',
        '/fields/': 'Updating field...',
        
        // Work history
        '/work-history': 'Creating work entry...',
        '/work-history/': 'Updating work entry...',
        
        // Authentication
        '/login': 'Logging in...',
        '/register': 'Registering...',
        '/forgot-password': 'Sending email...',
        '/reset-password': 'Resetting password...',
        
        // Pesticide management
        '/pesticides/upload': 'Uploading...',
        '/pesticides/clear': 'Deleting...',
        
        // Default fallback
        'default': 'Processing...'
    };
    
    // Try to get localized messages from a global variable set by the server
    const loadingMessages = window.loadingMessages || defaultLoadingMessages;
    
    /**
     * Get appropriate loading message based on form action
     */
    function getLoadingMessage(form) {
        const action = form.getAttribute('action') || '';
        const method = form.getAttribute('method') || 'GET';
        
        // Check for specific patterns
        for (const pattern in loadingMessages) {
            if (pattern !== 'default' && action.includes(pattern)) {
                return loadingMessages[pattern];
            }
        }
        
        // Check if it's a delete operation (check both action and button text)
        if (action.includes('/delete') || form.querySelector('button[type="submit"]')?.textContent?.includes('削除') || form.querySelector('button[type="submit"]')?.textContent?.includes('Delete')) {
            return loadingMessages['/delete'];
        }
        
        return loadingMessages.default;
    }
    
    /**
     * Show loading modal
     */
    function showLoadingModal(message) {
        const modal = document.getElementById('loadingModal');
        const messageElement = document.getElementById('loadingMessage');
        
        if (modal && messageElement) {
            messageElement.textContent = message;
            $(modal).modal({ backdrop: 'static', keyboard: false });
        }
    }
    
    /**
     * Initialize form submission handlers
     */
    function initializeFormHandlers() {
        const forms = document.querySelectorAll('form');
        
        forms.forEach(function(form) {
            form.addEventListener('submit', function(event) {
                if (event.defaultPrevented) return;
                // Disable every submit button in the form (forms may have more
                // than one, e.g. Save / Save and add another), so the clicked
                // button is always covered and cannot be activated twice.
                const submitButtons = form.querySelectorAll('button[type="submit"], input[type="submit"]');

                // Prevent multiple submissions by disabling the submit buttons
                submitButtons.forEach(function(button) {
                    button.disabled = true;
                });

                // Get appropriate loading message and show modal
                const message = getLoadingMessage(form);
                showLoadingModal(message);

                // Re-enable buttons after a delay as fallback (in case of errors)
                setTimeout(function() {
                    submitButtons.forEach(function(button) {
                        button.disabled = false;
                    });
                }, 10000); // 10 seconds timeout
            });
        });
    }
    
    // Initialize when DOM is ready
    document.addEventListener('DOMContentLoaded', initializeFormHandlers);
    
    // Re-initialize if new forms are added dynamically
    window.initializeFormHandlers = initializeFormHandlers;
})();