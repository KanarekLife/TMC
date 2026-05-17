NPM ?= npm
NG  ?= npx ng

.PHONY: all install build start serve watch test clean distclean

all: build

install:
	$(NPM) install

build:
	$(NPM) run build

start serve:
	$(NPM) start

watch:
	$(NPM) run watch

test:
	$(NPM) test

clean:
	rm -rf dist .angular/cache

distclean: clean
	rm -rf node_modules
