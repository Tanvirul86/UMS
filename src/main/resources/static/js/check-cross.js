$('.checkmark').toggle();
$('#toggle').click(function() {
    //$('.circle-loader').toggleClass('load-complete');
    $('.checkmark').toggle();
});

$('#toggle-cross').click(function() {
    //$('.circle-loader').toggleClass('load-complete');
    $post.toggleClass("animateElement");
});

var $post = $(".addClass");

setInterval(function(){
    /* $post.removeClass("animateElement") */
    setTimeout(function(){
        /* $post.addClass("animateElement") */
    }, 1000);
}, 4000);

